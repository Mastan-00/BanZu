package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.OverrideRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Checks card history searches without relying on the database. 
 * If the card ID is empty, the service throws an exception instead of searching.
 */
class CardHistoryServiceTest {

    private final Map<String, FuelCard> cards = new HashMap<>();
    private final Map<String, List<FillUp>> histories = new HashMap<>();
    private final Map<Integer, SupervisorOverride> overrides = new HashMap<>();
    private final List<String> searchedCardIDs = new ArrayList<>();
    private CardHistoryService service;

    @BeforeEach
    void setUp() {
        service = new CardHistoryService(new FakeCards(), new FakeFillUps(), new FakeOverrides());
    }

    @Test
    void knownCardHistory() {
        FuelCard card = new FuelCard("C0000001", CardState.OVERRIDDEN);
        FillUp fillUp = new FillUp(41, "C0000001", 1, 2,
                LocalDateTime.of(2026, 12, 14, 10, 30), 10_000, 10.0);
        FillUp overriddenFillUp = new FillUp(42, "C0000001", 1, 2,
                LocalDateTime.of(2026, 12, 14, 11, 30), 12_000, 12.0);
        SupervisorOverride override = new SupervisorOverride("C0000001", 3, "Emergency",
                LocalDateTime.of(2026, 12, 14, 11, 25));
        cards.put(card.getCardID(), card);
        histories.put(card.getCardID(), List.of(fillUp, overriddenFillUp));
        overrides.put(overriddenFillUp.getFillUpId(), override);

        Optional<CardHistoryResult> result = service.findHistory("  c0000001 ");

        assertTrue(result.isPresent());
        assertEquals(card, result.orElseThrow().card());
        assertEquals(CardState.OVERRIDDEN, result.orElseThrow().card().getState());
        assertEquals(List.of(new CardHistoryEntry(fillUp, false),
                new CardHistoryEntry(overriddenFillUp, true)), result.orElseThrow().fillUps());
        assertEquals(List.of("C0000001"), searchedCardIDs);
    }

    @Test
    void unknownCardWithoutSearchingFillUps() {
        Optional<CardHistoryResult> result = service.findHistory("C9999999");

        assertTrue(result.isEmpty());
        assertTrue(searchedCardIDs.isEmpty());
    }
    
    @Test
    void KnownCardWithNoFillUps() {
        cards.put("C0000001", new FuelCard("C0000001"));

        Optional<CardHistoryResult> result = service.findHistory("C0000001");

        assertTrue(result.isPresent());
        assertTrue(result.orElseThrow().fillUps().isEmpty());
        assertEquals(List.of("C0000001"), searchedCardIDs);
    }

    @Test
    void rejectsBlankCard() {
        assertThrows(IllegalArgumentException.class, () -> service.findHistory("  "));
        assertTrue(searchedCardIDs.isEmpty());
    }

    /**
     * Tests if the returned history list is immutable, 
     * so the caller cannot add or remove entries.
     */
    @Test
    void historyIsImmutable() {
        String cardID = "C0000001";
        FillUp fillUp = new FillUp(41, cardID, 1, 2,
                LocalDateTime.of(2026, 12, 14, 10, 30), 10_000, 10.0);
        cards.put(cardID, new FuelCard(cardID));
        histories.put(cardID, List.of(fillUp));

        List<CardHistoryEntry> history = service.findHistory(cardID).orElseThrow().fillUps();

        assertThrows(UnsupportedOperationException.class,
                () -> history.add(new CardHistoryEntry(fillUp, false)));
    }

    /**
     * FakeCards gets card  history from the test's in-memory card map instead of the database.
     */
    private class FakeCards implements CardRepository {
        /** Returns the card stored under the requested ID, if present. */
        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(cards.get(cardID));
        }

        @Override
        public void updateState(FuelCard card) {
            throw new UnsupportedOperationException("Card history searches do not update cards.");
        }
    }

    /**
     * FakeFillUps gets fill-up history lookups from the test's in-memory history map.
     */
    private class FakeFillUps implements FillUpRepository {
        
        @Override
        public int save(FillUp fillUp) {
            throw new UnsupportedOperationException("Card history searches do not save fill-ups.");
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            throw new UnsupportedOperationException("Card history searches do not load the latest fill-up.");
        }
        
        /** Returns the history recorded for the requested card ID. */
        @Override
        public List<FillUp> findByCard(String cardID) {
            searchedCardIDs.add(cardID);
            return histories.getOrDefault(cardID, List.of());
        }
    }

    private class FakeOverrides implements OverrideRepository {
        @Override
        public int saveWithFillUp(FillUp fillUp, SupervisorOverride override) {
            throw new UnsupportedOperationException("Card history searches do not save overrides.");
        }

        @Override
        public Optional<SupervisorOverride> findByFillUp(int fillUpId) {
            return Optional.ofNullable(overrides.get(fillUpId));
        }
    }
}
