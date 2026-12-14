package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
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
    private final List<String> searchedCardIDs = new ArrayList<>();
    private CardHistoryService service;

    @BeforeEach
    void setUp() {
        service = new CardHistoryService(new FakeCards(), new FakeFillUps());
    }

    @Test
    void knownCardHistory() {
        FuelCard card = new FuelCard("C0000001");
        FillUp fillUp = new FillUp("C0000001", 1, 2,
                LocalDateTime.of(2026, 12, 14, 10, 30), 10_000, 10.0);
        cards.put(card.getCardID(), card);
        histories.put(card.getCardID(), List.of(fillUp));

        Optional<List<FillUp>> result = service.findHistory("  c0000001 ");

        assertTrue(result.isPresent());
        assertEquals(List.of(fillUp), result.orElseThrow());
        assertEquals(List.of("C0000001"), searchedCardIDs);
    }

    @Test
    void unknownCardWithoutSearchingFillUps() {
        Optional<List<FillUp>> result = service.findHistory("C9999999");

        assertTrue(result.isEmpty());
        assertTrue(searchedCardIDs.isEmpty());
    }
    
    @Test
    void KnownCardWithNoFillUps() {
        cards.put("C0000001", new FuelCard("C0000001"));

        Optional<List<FillUp>> result = service.findHistory("C0000001");

        assertTrue(result.isPresent());
        assertTrue(result.orElseThrow().isEmpty());
        assertEquals(List.of("C0000001"), searchedCardIDs);
    }

    @Test
    void rejectsBlankCard() {
        assertThrows(IllegalArgumentException.class, () -> service.findHistory("  "));
        assertTrue(searchedCardIDs.isEmpty());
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
}
