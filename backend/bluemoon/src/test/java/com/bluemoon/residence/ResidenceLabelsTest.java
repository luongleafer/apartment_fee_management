package com.bluemoon.residence;

import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.service.ResidenceLabels;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResidenceLabelsTest {

    @Test
    void everyEnumConstantHasLabel() {
        List<Class<? extends Enum<?>>> supportedEnums = List.of(
                ApartmentStatus.class,
                ApartmentType.class,
                Gender.class,
                ResidenceType.class,
                ResidentStatus.class,
                RelationToHead.class
        );

        for (Class<? extends Enum<?>> enumClass : supportedEnums) {
            for (Enum<?> constant : enumClass.getEnumConstants()) {
                String label = ResidenceLabels.of(constant);
                assertNotNull(label, () -> "Label must not be null for " + enumClass.getSimpleName() + "." + constant);
                assertFalse(label.isBlank(), () -> "Label must not be blank for " + enumClass.getSimpleName() + "." + constant);
            }
        }

        assertEquals("Trống", ResidenceLabels.of(ApartmentStatus.VACANT));
        assertEquals("Đang ở", ResidenceLabels.of(ApartmentStatus.OCCUPIED));
        assertEquals("Tiêu chuẩn", ResidenceLabels.of(ApartmentType.STANDARD));
        assertEquals("Penthouse", ResidenceLabels.of(ApartmentType.PENTHOUSE));
        assertEquals("Nam", ResidenceLabels.of(Gender.MALE));
        assertEquals("Nữ", ResidenceLabels.of(Gender.FEMALE));
        assertEquals("Thường trú", ResidenceLabels.of(ResidenceType.PERMANENT));
        assertEquals("Tạm trú", ResidenceLabels.of(ResidenceType.TEMPORARY));
        assertEquals("Đang ở", ResidenceLabels.of(ResidentStatus.ACTIVE));
        assertEquals("Đã chuyển đi", ResidenceLabels.of(ResidentStatus.MOVED_OUT));
        assertEquals("Đã mất", ResidenceLabels.of(ResidentStatus.DECEASED));
        assertEquals("Chủ hộ", ResidenceLabels.of(RelationToHead.HEAD));
        assertEquals("Vợ/Chồng", ResidenceLabels.of(RelationToHead.SPOUSE));
        assertEquals("Con", ResidenceLabels.of(RelationToHead.CHILD));
        assertEquals("Cha/Mẹ", ResidenceLabels.of(RelationToHead.PARENT));
        assertEquals("Anh/chị/em", ResidenceLabels.of(RelationToHead.SIBLING));
        assertEquals("Ông/Bà", ResidenceLabels.of(RelationToHead.GRANDPARENT));
        assertEquals("Cháu", ResidenceLabels.of(RelationToHead.GRANDCHILD));
        assertEquals("Con dâu/rể", ResidenceLabels.of(RelationToHead.CHILD_IN_LAW));
        assertEquals("Khác", ResidenceLabels.of(RelationToHead.OTHER));
    }

    @Test
    void nullReturnsEmptyString() {
        assertEquals("", ResidenceLabels.of(null));
    }

    @Test
    void unsupportedEnumThrowsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> ResidenceLabels.of(ResidenceChangeType.MOVE_IN));
    }
}
