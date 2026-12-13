package in.edutenant.common;

/** Who a person is in the system. Access rules are built on this. */
public enum Role {
    /** The platform owner. Creates schools. Belongs to no school. */
    SUPER_ADMIN,
    /** Runs one school: students, classes, fees, notices. */
    SCHOOL_ADMIN,
    /** Teaches assigned classes: attendance for those classes only. */
    TEACHER,
    /** A guardian: sees only their own linked children. */
    PARENT
}
