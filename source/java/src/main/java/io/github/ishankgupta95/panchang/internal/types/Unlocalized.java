package io.github.ishankgupta95.panchang.internal.types;

import io.github.ishankgupta95.panchang.types.Elements.BhadraLocation;
import io.github.ishankgupta95.panchang.types.Elements.ChoghadiyaQuality;
import io.github.ishankgupta95.panchang.types.Elements.DayNightSegment;
import java.time.Instant;
import java.util.List;

/**
 * Results before they have local times: {@code Unlocalized} of {@code types/elements.ts}, one type for each use. Those
 * the public functions return are in {@code Elements}.
 */
public final class Unlocalized {
    private Unlocalized() {
    }

    public record UnlocalizedDurMuhurtaPeriod(
        Instant start,
        Instant end,
        DayNightSegment segment) {
    }

    public record UnlocalizedChoghadiyaSlot(
        Instant start,
        Instant end,
        int index,
        String name,
        ChoghadiyaQuality quality,
        String qualityName) {
    }

    public record UnlocalizedHoraSlot(
        Instant start,
        Instant end,
        int planetIndex,
        String planet) {
    }

    public record UnlocalizedBhadraVasaSegment(
        Instant start,
        Instant end,
        BhadraLocation location,
        String locationName) {
    }

    public record UnlocalizedBhadraInfo(
        Instant start,
        Instant end,
        BhadraLocation location,
        String locationName,
        List<UnlocalizedBhadraVasaSegment> vasa,
        boolean isActive) {
    }
}
