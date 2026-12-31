package dev.terraflux.fabric;

import dev.terraflux.fabric.SurvivalNoticeState.Hint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SurvivalNoticeStateTest {
	private final SurvivalNoticeState state = new SurvivalNoticeState();

	@Test
	void reexposureImmediatelyReplacesShelterButAllClearWaits() {
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(0, true, true, 3).key());
		assertNull(state.tick(1, true, false, 3));
		assertNull(state.tick(2, true, true, 3));
		assertNull(state.tick(99, true, false, 3));
		assertEquals("actionbar.terraflux.blizzard.sheltered", state.tick(100, true, false, 3).key());
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(101, true, true, 3).key());
		assertNull(state.tick(102, true, true, 3));
		assertNull(state.tick(200, true, false, 3));
		assertEquals("actionbar.terraflux.blizzard.sheltered", state.tick(201, true, false, 3).key());
	}

	@Test
	void seasonHasPriorityThenDangerThenQueuedHintWithCurrentRadius() {
		state.seasonAnnounced(10);
		assertNull(state.hint(Hint.ROOF, 11, 3));
		assertNull(state.tick(69, true, true, 3));
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(70, true, true, 3).key());
		assertNull(state.tick(129, true, true, 8));
		var roof = state.tick(130, true, true, 8);
		assertEquals("actionbar.terraflux.hint.roof", roof.key());
		assertArrayEquals(new Object[]{8}, roof.arguments());
	}

	@Test
	void disablingHintsClearsQueuedMessagesButPreservesSeasonPriority() {
		state.seasonAnnounced(10);
		assertNull(state.hint(Hint.THIN_ICE, 11, 3));
		state.clearSurvival();
		assertNull(state.tick(12, true, true, 3));
		assertNull(state.tick(70, false, false, 3));
		assertEquals("actionbar.terraflux.hint.thin_ice", state.hint(Hint.THIN_ICE, 71, 3).key());
		state.seasonAnnounced(72);
		state.disconnect();
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(73, true, true, 3).key());
	}

	@Test
	void newStormOverridesOrdinaryHint() {
		state.hint(Hint.THIN_ICE, 0, 3);
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(1, true, true, 3).key());
		assertNull(state.tick(2, false, false, 3));
		assertEquals("actionbar.terraflux.blizzard.exposed", state.tick(3, true, true, 3).key());
	}

	@ParameterizedTest
	@ValueSource(ints = {1, 3, 8})
	void roofAndIceHintsAreShownOncePerSession(int radius) {
		var roof = state.hint(Hint.ROOF, 0, radius);
		assertEquals(radius == 1 ? "actionbar.terraflux.hint.roof.one" : "actionbar.terraflux.hint.roof", roof.key());
		assertArrayEquals(radius == 1 ? new Object[0] : new Object[]{radius}, roof.arguments());
		assertNull(state.hint(Hint.THIN_ICE, 1, radius));
		assertNull(state.hint(Hint.THIN_ICE, 2, radius));
		assertNull(state.tick(59, false, false, radius));
		var ice = state.tick(60, false, false, radius);
		assertEquals("actionbar.terraflux.hint.thin_ice", ice.key());
		assertEquals(0, ice.arguments().length);
		state.disconnect();
		assertNull(state.hint(Hint.ROOF, 120, radius));
		assertNull(state.hint(Hint.THIN_ICE, 121, radius));
	}
}
