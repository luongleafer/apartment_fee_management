import { Box, Flex, Text, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import {
  formatDate,
  formatEnumLabel,
  RESIDENCE_CHANGE_LABELS,
} from 'utils/formatters';
import {
  RELATION_VALUES,
  RESIDENCE_CHANGE_TYPES,
  RESIDENCE_TYPE_VALUES,
  residenceChangeColumns,
} from './ColumnsData';
import { isFormError } from 'components/tables/ServerTable';

const emptyResident = {
  householdId: '',
  fullName: '',
  dateOfBirth: '',
  gender: '',
  idNumber: '',
  relationToHead: 'CHILD',
  residenceType: 'PERMANENT',
};

// Client validation per residence.md lines 185-192 (required fields by
// change type). changeDate + type are always required.
export function validateResidenceChange(form = {}) {
  const errors = {};
  const has = (value) => value !== undefined && value !== null && String(value).trim() !== '';
  if (!form.type) errors.type = 'Loại thay đổi là bắt buộc.';
  if (!form.changeDate) errors.changeDate = 'Ngày thay đổi là bắt buộc.';
  const needsHousehold = true; // every type requires householdId
  if (needsHousehold && !has(form.householdId)) {
    errors.householdId = 'Hộ gia đình là bắt buộc.';
  }
  if ((form.type === 'BIRTH' || form.type === 'MOVE_IN') && !has(form.relationToHead)) {
    errors.relationToHead = 'Quan hệ với chủ hộ là bắt buộc.';
  }
  if (form.type === 'TRANSFER') {
    if (!has(form.fromHouseholdId)) {
      errors.fromHouseholdId = 'Hộ gia đình nguồn là bắt buộc khi chuyển hộ.';
    }
    if (!has(form.relationToHead)) {
      errors.relationToHead = 'Quan hệ với chủ hộ là bắt buộc.';
    }
  }
  if (form.type === 'HEAD_CHANGE' && !has(form.previousHeadId)) {
    errors.previousHeadId = 'Chủ hộ trước là bắt buộc.';
  }
  return errors;
}

function changeFieldValue(row, accessor) {
  if (accessor === 'type') {
    // Residence-change TRANSFER ('Chuyển hộ') needs the scoped label map;
    // the flat map's TRANSFER is the billing payment method.
    return formatEnumLabel(row[accessor], RESIDENCE_CHANGE_LABELS) || row[accessor] || '';
  }
  if (accessor === 'relationToHead') {
    return formatEnumLabel(row[accessor]) || row[accessor] || '';
  }
  if (accessor === 'changeDate') return formatDate(row[accessor]);
  return row[accessor] ?? '';
}

/**
 * Create (under a household) / edit / view resident.
 * - householdId is chosen via FormSelect populated from the households
 *   list query when options are available; a numeric input is the fallback
 *   when the list query returned no rows yet (avoids a dead-end form).
 * - edit/view never show householdId as editable (transfers go through
 *   residence changes); the view shows status and the change history.
 * - gender is a free varchar in the ERD (no enum documented), so it is a
 *   plain text input — no invented enum values.
 */
const ResidentModal = ({
  isOpen,
  onClose,
  mode,
  residentData,
  householdOptions = [],
  changes = [],
  canWrite = false,
  onAddChange,
  onSubmit,
}) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyResident);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
    if (mode === 'create') {
      setFormData({
        ...emptyResident,
        householdId: householdOptions[0]?.id ?? '',
      });
    } else {
      setFormData({
        householdId: residentData?.householdId ?? '',
        fullName: residentData?.fullName || '',
        dateOfBirth: residentData?.dateOfBirth || '',
        gender: residentData?.gender || '',
        idNumber: residentData?.idNumber || '',
        relationToHead: residentData?.relationToHead || 'CHILD',
        residenceType: residentData?.residenceType || 'PERMANENT',
      });
    }
    // householdOptions only seeds the create default on open.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, mode, residentData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validate = () => {
    const errors = {};
    if (mode === 'create' && !String(formData.householdId).trim()) {
      errors.householdId = 'Hộ gia đình là bắt buộc.';
    }
    if (!formData.fullName.trim()) errors.fullName = 'Họ và tên là bắt buộc.';
    if (!formData.dateOfBirth) errors.dateOfBirth = 'Ngày sinh là bắt buộc.';
    if (!formData.gender.trim()) errors.gender = 'Giới tính là bắt buộc.';
    if (!formData.relationToHead) errors.relationToHead = 'Quan hệ là bắt buộc.';
    if (!formData.residenceType) errors.residenceType = 'Loại cư trú là bắt buộc.';
    return errors;
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validate();
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setIsSubmitting(true);
    try {
      const result = await onSubmit(formData);
      if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const title =
    mode === 'create'
      ? 'Tạo nhân khẩu'
      : mode === 'edit'
        ? 'Sửa nhân khẩu'
        : 'Chi tiết nhân khẩu';
  const readOnly = mode === 'view';
  const changeRows = Array.isArray(changes) ? changes : changes?.content || [];

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      size="3xl"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          {!readOnly && (
            <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
              Lưu
            </ActionButton>
          )}
          <ActionButton type="button" variant="whiteBrand" onClick={onClose} ml={3}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        {mode === 'create' &&
          (householdOptions.length > 0 ? (
            <FormSelect
              label="Hộ gia đình"
              labelColor={textColor}
              showRequired
              name="householdId"
              value={String(formData.householdId)}
              onChange={handleChange}
              errorText={fieldErrors.householdId}
            >
              {householdOptions.map((household) => (
                <option key={household.id} value={String(household.id)}>
                  Hộ gia đình {household.id}
                  {household.apartmentId ? ` (Căn hộ ${household.apartmentId})` : ''}
                </option>
              ))}
            </FormSelect>
          ) : (
            <FormInput
              label="Mã hộ gia đình"
              labelColor={textColor}
              showRequired
              type="number"
              name="householdId"
              value={formData.householdId}
              onChange={handleChange}
              errorText={fieldErrors.householdId}
            />
          ))}
        <FormInput
          label="Họ và tên"
          labelColor={textColor}
          showRequired={!readOnly}
          name="fullName"
          value={formData.fullName}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.fullName}
        />
        <FormInput
          label="Ngày sinh"
          labelColor={textColor}
          showRequired={!readOnly}
          type="date"
          name="dateOfBirth"
          value={formData.dateOfBirth}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.dateOfBirth}
        />
        <FormInput
          label="Giới tính"
          labelColor={textColor}
          showRequired={!readOnly}
          name="gender"
          value={formData.gender}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.gender}
        />
        <FormInput
          label="Số CCCD/Định danh"
          labelColor={textColor}
          name="idNumber"
          value={formData.idNumber}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.idNumber}
        />
        <FormSelect
          label="Quan hệ với chủ hộ"
          labelColor={textColor}
          showRequired={!readOnly}
          name="relationToHead"
          value={formData.relationToHead}
          onChange={handleChange}
          isReadOnly={readOnly}
          isDisabled={readOnly}
          errorText={fieldErrors.relationToHead}
        >
          {RELATION_VALUES.map((value) => (
            <option key={value} value={value}>
              {formatEnumLabel(value)}
            </option>
          ))}
        </FormSelect>
        <FormSelect
          label="Loại cư trú"
          labelColor={textColor}
          showRequired={!readOnly}
          name="residenceType"
          value={formData.residenceType}
          onChange={handleChange}
          isDisabled={readOnly}
          errorText={fieldErrors.residenceType}
        >
          {RESIDENCE_TYPE_VALUES.map((value) => (
            <option key={value} value={value}>
              {formatEnumLabel(value)}
            </option>
          ))}
        </FormSelect>
        {readOnly && (
          <Box>
            <Text fontSize="sm">Mã hộ gia đình: {residentData?.householdId ?? ''}</Text>
            <Text fontSize="sm">Trạng thái: {formatEnumLabel(residentData?.status)}</Text>
            <Text fontSize="sm" fontWeight="700" mt="12px" mb="4px">
              Thay đổi cư trú
            </Text>
            {changeRows.length === 0 ? (
              <Text fontSize="sm">Chưa ghi nhận thay đổi cư trú nào.</Text>
            ) : (
              changeRows.map((change) => (
                <Text key={change.id} fontSize="sm">
                  {residenceChangeColumns
                    .map(({ accessor }) => changeFieldValue(change, accessor))
                    .filter(Boolean)
                    .join(' · ')}
                </Text>
              ))
            )}
            {canWrite && (
              <ActionButton type="button" mt="12px" onClick={() => onAddChange?.(residentData)}>
                Thêm thay đổi
              </ActionButton>
            )}
          </Box>
        )}
      </Flex>
    </BaseModal>
  );
};

const emptyChange = {
  type: 'MOVE_IN',
  householdId: '',
  fromHouseholdId: '',
  previousHeadId: '',
  relationToHead: '',
  changeDate: '',
  note: '',
  newHeadId: '',
};

export function ResidenceChangeModal({ isOpen, onClose, residentData, onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyChange);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFormData({
      ...emptyChange,
      householdId: residentData?.householdId ?? '',
    });
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
  }, [isOpen, residentData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validateResidenceChange(formData);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setIsSubmitting(true);
    try {
      const result = await onSubmit(formData);
      if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const type = formData.type;
  const showRelation =
    type === 'BIRTH' || type === 'MOVE_IN' || type === 'TRANSFER';
  const showFrom = type === 'TRANSFER';
  const showPreviousHead = type === 'HEAD_CHANGE';

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title="Thêm thay đổi cư trú"
      size="3xl"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          <ActionButton type="submit" isLoading={isSubmitting} isDisabled={isSubmitting}>
            Lưu
          </ActionButton>
          <ActionButton type="button" variant="whiteBrand" onClick={onClose} ml={3}>
            Đóng
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        <Text fontSize="sm">
          Nhân khẩu: {residentData?.fullName || residentData?.id || ''}
        </Text>
        <FormSelect
          label="Loại thay đổi"
          labelColor={textColor}
          showRequired
          name="type"
          value={formData.type}
          onChange={handleChange}
          errorText={fieldErrors.type}
        >
          {RESIDENCE_CHANGE_TYPES.map((value) => (
            <option key={value} value={value}>
              {formatEnumLabel(value, RESIDENCE_CHANGE_LABELS)}
            </option>
          ))}
        </FormSelect>
        <FormInput
          label={type === 'TRANSFER' ? 'Mã hộ gia đình đích' : 'Mã hộ gia đình'}
          labelColor={textColor}
          showRequired
          type="number"
          name="householdId"
          value={formData.householdId}
          onChange={handleChange}
          errorText={fieldErrors.householdId}
        />
        {showFrom && (
          <FormInput
            label="Mã hộ gia đình nguồn"
            labelColor={textColor}
            showRequired
            type="number"
            name="fromHouseholdId"
            value={formData.fromHouseholdId}
            onChange={handleChange}
            errorText={fieldErrors.fromHouseholdId}
          />
        )}
        {showPreviousHead && (
          <FormInput
            label="Mã chủ hộ trước"
            labelColor={textColor}
            showRequired
            type="number"
            name="previousHeadId"
            value={formData.previousHeadId}
            onChange={handleChange}
            errorText={fieldErrors.previousHeadId}
          />
        )}
        {showRelation && (
          <FormSelect
            label="Quan hệ với chủ hộ"
            labelColor={textColor}
            showRequired
            name="relationToHead"
            value={formData.relationToHead}
            onChange={handleChange}
            errorText={fieldErrors.relationToHead}
          >
            <option value="">Chọn quan hệ</option>
            {RELATION_VALUES.map((value) => (
              <option key={value} value={value}>
                {formatEnumLabel(value)}
              </option>
            ))}
          </FormSelect>
        )}
        <FormInput
          label="Ngày thay đổi"
          labelColor={textColor}
          showRequired
          type="date"
          name="changeDate"
          value={formData.changeDate}
          onChange={handleChange}
          errorText={fieldErrors.changeDate}
        />
        <FormInput
          label="Mã chủ hộ mới"
          labelColor={textColor}
          type="number"
          name="newHeadId"
          value={formData.newHeadId}
          onChange={handleChange}
          errorText={fieldErrors.newHeadId}
        />
        <FormInput
          label="Ghi chú"
          labelColor={textColor}
          name="note"
          value={formData.note}
          onChange={handleChange}
          errorText={fieldErrors.note}
        />
      </Flex>
    </BaseModal>
  );
}

export default ResidentModal;
