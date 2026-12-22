/**
 * A Hindu calendar (panchang) and Jyotish engine with its own ephemeris. The packages under {@code internal} are never
 * exported.
 */
@SuppressWarnings("module") // The name ends in digits because the account's does.
module io.github.ishankgupta95.panchang {
    exports io.github.ishankgupta95.panchang;
    exports io.github.ishankgupta95.panchang.types;
}
