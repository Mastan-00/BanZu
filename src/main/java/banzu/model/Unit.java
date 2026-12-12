package banzu.model;

/** What the worker is typing: money or fuel. */
public enum Unit {
    IQD("IQD"),
    LITRES("Litres");

    /** The sample data uses this price: 30,000 IQD buys 40 litres. */
    public static final int PRICE_PER_LITRE_IQD = 750;

    private final String label;

    Unit(String label) {
        this.label = label;
    }

    /**
     * Turns the typed amount into money.
     *
     * @param amount what the worker typed, in this unit
     * @return the price in IQD
     */
    public int toIqd(double amount) {
        double iqd = this == IQD ? amount : amount * PRICE_PER_LITRE_IQD;
        return (int) Math.rint(iqd);
    }

    /**
     * Turns the typed amount into fuel.
     *
     * @param amount what the worker typed, in this unit
     * @return the fuel in litres
     */
    public double toLitres(double amount) {
        return this == LITRES ? amount : amount / PRICE_PER_LITRE_IQD;
    }

    @Override
    public String toString() {
        return label; // shown in the drop-down box
    }
}
