package in.edutenant.dashboard;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class DashboardDtos {

    /**
     * One dashboard shape for every role. `role` says which screen to draw; `tiles` are the big numbers
     * at the top; the lists below are filled in only where they apply to that role.
     */
    public record Dashboard(String role, String schoolName, List<Tile> tiles,
                            List<ClassLine> myClasses, List<ChildLine> myChildren,
                            List<SchoolLine> schools, Map<String, Object> extra) {
    }

    public record Tile(String label, String value, String hint) {
    }

    public record ClassLine(Long classId, String className, long studentCount,
                            boolean attendanceMarkedToday) {
    }

    public record ChildLine(Long studentId, String fullName, String className,
                            int attendancePercent30Days, BigDecimal feesOutstanding) {
    }

    public record SchoolLine(Long schoolId, String name, String code, long studentCount, boolean active) {
    }
}
