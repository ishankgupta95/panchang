package io.github.ishankgupta95.panchang.internal.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.ishankgupta95.panchang.testing.Golden;
import io.github.ishankgupta95.panchang.types.Options.Language;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ResolverTest {
    @FunctionalInterface
    private interface Resolve {
        String name(int index, Language lang);
    }

    private record Names(int count, Resolve resolve) {
    }

    @Test
    void everyNameIsThatOfTheTypeScript() {
        Golden golden = Golden.read("core/elements-golden.json").get("resolvers");
        Map<String, Names> resolvers = Map.of(
            "paksha", new Names(30, Resolver::resolvePakshaName),
            "tithi", new Names(30, Resolver::resolveTithiName),
            "nakshatra", new Names(27, Resolver::resolveNakshatraName),
            "yoga", new Names(27, Resolver::resolveYogaName),
            "anandadiYoga", new Names(28, Resolver::resolveAnandadiYogaName),
            "karana", new Names(60, Resolver::resolveKaranaName),
            "masa", new Names(12, Resolver::resolveMasaName),
            "chandraMasa", new Names(12, (i, lang) -> Resolver.resolveChandraMasaName(i, lang, false)),
            "chandraMasaAdhika", new Names(12, (i, lang) -> Resolver.resolveChandraMasaName(i, lang, true)));
        for (Language lang : Language.values()) {
            resolvers.forEach((what, names) -> assertEquals(
                golden.get(lang.value()).get(what).items().stream().map(Golden::str).toList(),
                IntStream.range(0, names.count).mapToObj(i -> names.resolve.name(i, lang)).toList(), what));
        }
    }
}
