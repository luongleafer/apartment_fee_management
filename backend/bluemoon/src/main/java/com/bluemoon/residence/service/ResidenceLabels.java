package com.bluemoon.residence.service;

import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;

import java.util.Map;

/**
 * Vietnamese display labels for residence enums used in Excel exports.
 */
public final class ResidenceLabels {

    private static final Map<Enum<?>, String> LABELS = Map.ofEntries(
            Map.entry(ApartmentStatus.VACANT, "Trống"),
            Map.entry(ApartmentStatus.OCCUPIED, "Đang ở"),
            Map.entry(ApartmentType.STANDARD, "Tiêu chuẩn"),
            Map.entry(ApartmentType.PENTHOUSE, "Penthouse"),
            Map.entry(Gender.MALE, "Nam"),
            Map.entry(Gender.FEMALE, "Nữ"),
            Map.entry(ResidenceType.PERMANENT, "Thường trú"),
            Map.entry(ResidenceType.TEMPORARY, "Tạm trú"),
            Map.entry(ResidentStatus.ACTIVE, "Đang ở"),
            Map.entry(ResidentStatus.MOVED_OUT, "Đã chuyển đi"),
            Map.entry(ResidentStatus.DECEASED, "Đã mất"),
            Map.entry(RelationToHead.HEAD, "Chủ hộ"),
            Map.entry(RelationToHead.SPOUSE, "Vợ/Chồng"),
            Map.entry(RelationToHead.CHILD, "Con"),
            Map.entry(RelationToHead.PARENT, "Cha/Mẹ"),
            Map.entry(RelationToHead.SIBLING, "Anh/chị/em"),
            Map.entry(RelationToHead.GRANDPARENT, "Ông/Bà"),
            Map.entry(RelationToHead.GRANDCHILD, "Cháu"),
            Map.entry(RelationToHead.CHILD_IN_LAW, "Con dâu/rể"),
            Map.entry(RelationToHead.OTHER, "Khác")
    );

    private ResidenceLabels() {
    }

    public static String of(Enum<?> value) {
        if (value == null) {
            return "";
        }
        String label = LABELS.get(value);
        if (label == null) {
            throw new IllegalStateException(
                    "Missing label for enum constant: "
                            + value.getDeclaringClass().getSimpleName()
                            + "."
                            + value.name()
            );
        }
        return label;
    }
}
