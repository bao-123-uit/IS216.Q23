package com.goatweddings.modules.system.user.entity;

/**
 * Enum representing staff subtypes for users with role = STAFF.
 * Maps to PostgreSQL ENUM type: staff_type_enum
 *
 * <p>Only applicable when {@link UserRole#STAFF} is assigned.
 * ADMIN and MANAGER roles do not use this field.</p>
 */
public enum StaffType {

    /** Nhân viên phục vụ bàn */
    WAITSTAFF("Waitstaff", "Nhân viên phục vụ bàn tiệc"),

    /** Nhân viên chạy bàn / hỗ trợ phục vụ */
    RUNNER("Runner", "Nhân viên chạy bàn, hỗ trợ mang thức ăn"),

    /** Nhân viên lễ tân */
    RECEPTIONIST("Receptionist", "Nhân viên đón tiếp khách tại cổng / sảnh"),

    /** PG / PB tiếp thị */
    PG_PB("PG/PB", "Nhân viên tiếp thị, hướng dẫn khách"),

    /** Nhân viên pha chế */
    BARTENDER("Bartender", "Nhân viên pha chế đồ uống tại quầy bar"),

    /** Nhân viên bếp */
    KITCHEN_STAFF("Kitchen Staff", "Nhân viên bếp, chế biến món ăn"),

    /** Nhân viên trang trí */
    DECORATOR("Decorator", "Nhân viên trang trí sảnh tiệc"),

    /** Nhân viên dọn dẹp */
    HOUSEKEEPING("Housekeeping", "Nhân viên vệ sinh và dọn dẹp"),

    /** Bảo vệ / trông giữ xe */
    SECURITY_VALET("Security/Valet", "Nhân viên bảo vệ và trông giữ xe"),

    /** Kỹ thuật âm thanh & ánh sáng */
    SOUND_LIGHTING_TECHNICIAN("Sound & Lighting Technician", "Kỹ thuật viên âm thanh và ánh sáng"),

    /** MC dẫn chương trình */
    MC("MC", "Người dẫn chương trình tiệc cưới"),

    /** Ban nhạc / nhạc sĩ */
    MUSICIANS_BAND("Musicians/Band", "Ban nhạc hoặc nhạc sĩ biểu diễn"),

    /** Nhiếp ảnh gia */
    PHOTOGRAPHER("Photographer", "Nhiếp ảnh gia chụp ảnh tiệc cưới"),

    /** Quay phim */
    VIDEOGRAPHER("Videographer", "Quay phim ghi lại tiệc cưới"),

    /** Chuyên gia trang điểm */
    MAKEUP_ARTIST("Makeup Artist", "Chuyên gia trang điểm cô dâu"),

    /** Tài xế */
    CHAUFFEUR_DRIVER("Chauffeur/Driver", "Tài xế xe hoa và xe đưa đón"),

    /** Thợ làm bánh */
    BAKER_PASTRY_CHEF("Baker/Pastry Chef", "Thợ làm bánh cưới và bánh ngọt");

    /** Tên hiển thị tiếng Anh */
    private final String displayName;

    /** Mô tả công việc tiếng Việt */
    private final String description;

    StaffType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
