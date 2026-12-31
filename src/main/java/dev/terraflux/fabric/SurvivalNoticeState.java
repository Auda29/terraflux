package dev.terraflux.fabric;

import java.util.EnumSet;

/** Per-player action bar timing. All deadlines use server game ticks. */
final class SurvivalNoticeState {
	enum Hint { ROOF, THIN_ICE }
	record Message(String key, Object... arguments) {}

	private final EnumSet<Hint> seen = EnumSet.noneOf(Hint.class);
	private final EnumSet<Hint> pending = EnumSet.noneOf(Hint.class);
	private boolean warned;
	private long seasonBusyUntil;
	private long shelterCooldownUntil;
	private long hintBusyUntil;

	boolean hasSeenHints() {
		return !seen.isEmpty();
	}

	void disconnect() {
		seasonBusyUntil = 0;
		clearSurvival();
	}

	void clearSurvival() {
		warned = false;
		shelterCooldownUntil = hintBusyUntil = 0;
		pending.clear();
	}

	void seasonAnnounced(long now) {
		seasonBusyUntil = now + 60;
	}

	Message hint(Hint hint, long now, int roofRadius) {
		if (!seen.contains(hint)) pending.add(hint);
		return nextHint(now, roofRadius);
	}

	private Message nextHint(long now, int roofRadius) {
		if (pending.isEmpty() || now < seasonBusyUntil || now < hintBusyUntil) return null;
		Hint hint = pending.iterator().next();
		pending.remove(hint);
		seen.add(hint);
		hintBusyUntil = now + 60;
		return switch (hint) {
			case THIN_ICE -> new Message("actionbar.terraflux.hint.thin_ice");
			case ROOF -> roofRadius == 1 ? new Message("actionbar.terraflux.hint.roof.one")
					: new Message("actionbar.terraflux.hint.roof", roofRadius);
		};
	}

	Message tick(long now, boolean localBlizzard, boolean exposed, int roofRadius) {
		if (!localBlizzard) {
			warned = false;
		} else if (now >= seasonBusyUntil && exposed != warned) {
			// Only the all-clear can wait. Danger supersedes both shelter and ordinary hints.
			if (exposed || (now >= shelterCooldownUntil && now >= hintBusyUntil)) {
				warned = exposed;
				shelterCooldownUntil = now + 100;
				hintBusyUntil = now + 60;
				return new Message(exposed ? "actionbar.terraflux.blizzard.exposed"
						: "actionbar.terraflux.blizzard.sheltered");
			}
		}
		return nextHint(now, roofRadius);
	}
}
