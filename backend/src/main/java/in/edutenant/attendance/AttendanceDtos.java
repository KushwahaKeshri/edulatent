package in.edutenant.attendance;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public class AttendanceDtos {

    /** One child on the class sheet for a given day, with whatever was already marked. */
    public record SheetRow(Long studentId, String fullName, String rollNo, String status, String remark) {
    }

    public record Sheet(Long classId, String className, LocalDate onDate, boolean alreadyMarked,
                        List<SheetRow> rows) {
    }

    public record MarkEntry(@NotNull Long studentId, @NotNull String status, String remark) {
    }

    public record MarkRequest(@NotNull Long classId, @NotNull LocalDate onDate,
                              @NotNull List<MarkEntry> entries) {
    }

    public record HistoryDay(LocalDate onDate, String status, String remark) {
    }

    public record StudentHistory(Long studentId, String fullName, LocalDate from, LocalDate to,
                                 long daysMarked, long daysPresent, int percentPresent,
                                 List<HistoryDay> days) {
    }
}
