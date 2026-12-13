import { Flex, Text, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import ConfirmModal from 'components/modals/ConfirmModal';
import { RESIDENCE_TYPE_VALUES } from './ColumnsData';
import { isFormError } from 'components/tables/ServerTable';
import { formatEnumLabel } from 'utils/formatters';

const emptyCreate = {
  apartmentId: '',
  moveInDate: '',
  moveOutDate: '',
  headFullName: '',
  headDateOfBirth: '',
  headGender: '',
  headIdNumber: '',
  headResidenceType: 'PERMANENT',
};

function isFormShape(result) {
  return isFormError(result);
}

/**
 * Create / edit / view household.
 * - create submits {apartmentId, moveInDate, headResident:{fullName,
 *   dateOfBirth, gender, idNumber, relationToHead:'HEAD', residenceType}}
 *   built by the parent (rule 5: no empty household). Head fields are flat
 *   form state here (headFullName, ...) and mapped by the parent handler.
 * - edit submits exactly {apartmentId, moveInDate, moveOutDate}.
 * Errors ({fieldErrors,message} from the parent) keep the modal open and
 * the entered values intact.
 */
const HouseholdModal = ({ isOpen, onClose, mode, householdData, onSubmit }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyCreate);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
    if (mode === 'create') {
      setFormData(emptyCreate);
    } else {
      setFormData({
        ...emptyCreate,
        apartmentId: householdData?.apartmentId ?? '',
        moveInDate: householdData?.moveInDate || '',
        moveOutDate: householdData?.moveOutDate || '',
      });
    }
  }, [isOpen, mode, householdData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validate = () => {
    const errors = {};
    if (!String(formData.apartmentId).trim()) {
      errors.apartmentId = 'Căn hộ là bắt buộc.';
    }
    if (!formData.moveInDate) errors.moveInDate = 'Ngày chuyển đến là bắt buộc.';
    if (
      formData.moveOutDate &&
      formData.moveInDate &&
      formData.moveOutDate < formData.moveInDate
    ) {
      errors.moveOutDate = 'Ngày chuyển đi phải vào hoặc sau ngày chuyển đến.';
    }
    if (mode === 'create') {
      if (!formData.headFullName.trim()) {
        errors.headFullName = 'Họ và tên chủ hộ là bắt buộc.';
      }
      if (!formData.headDateOfBirth) {
        errors.headDateOfBirth = 'Ngày sinh của chủ hộ là bắt buộc.';
      }
      if (!formData.headGender.trim()) {
        errors.headGender = 'Giới tính của chủ hộ là bắt buộc.';
      }
    }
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
      if (isFormShape(result)) {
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
      ? 'Tạo hộ gia đình'
      : mode === 'edit'
        ? 'Sửa hộ gia đình'
        : 'Chi tiết hộ gia đình';
  const readOnly = mode === 'view';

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
        <FormInput
          label="Mã căn hộ"
          labelColor={textColor}
          showRequired={!readOnly}
          type="number"
          name="apartmentId"
          value={formData.apartmentId}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.apartmentId}
        />
        <FormInput
          label="Ngày chuyển đến"
          labelColor={textColor}
          showRequired={!readOnly}
          type="date"
          name="moveInDate"
          value={formData.moveInDate}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.moveInDate}
        />
        {mode !== 'create' && (
          <FormInput
            label="Ngày chuyển đi"
            labelColor={textColor}
            type="date"
            name="moveOutDate"
            value={formData.moveOutDate}
            onChange={handleChange}
            isReadOnly={readOnly}
            errorText={fieldErrors.moveOutDate}
          />
        )}
        {mode === 'create' && (
          <>
            <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">
              Chủ hộ
            </Text>
            <FormInput
              label="Họ và tên chủ hộ"
              labelColor={textColor}
              showRequired
              name="headFullName"
              value={formData.headFullName}
              onChange={handleChange}
              errorText={fieldErrors.headFullName}
            />
            <FormInput
              label="Ngày sinh của chủ hộ"
              labelColor={textColor}
              showRequired
              type="date"
              name="headDateOfBirth"
              value={formData.headDateOfBirth}
              onChange={handleChange}
              errorText={fieldErrors.headDateOfBirth}
            />
            <FormInput
              label="Giới tính của chủ hộ"
              labelColor={textColor}
              showRequired
              name="headGender"
              value={formData.headGender}
              onChange={handleChange}
              errorText={fieldErrors.headGender}
            />
            <FormInput
              label="Số CCCD/Định danh của chủ hộ"
              labelColor={textColor}
              name="headIdNumber"
              value={formData.headIdNumber}
              onChange={handleChange}
              errorText={fieldErrors.headIdNumber}
            />
            <FormInput
              label="Quan hệ với chủ hộ"
              labelColor={textColor}
              name="headRelationToHead"
              value={formatEnumLabel(formData.headRelationToHead || 'HEAD')}
              isReadOnly
            />
            <FormSelect
              label="Loại cư trú của chủ hộ"
              labelColor={textColor}
              showRequired
              name="headResidenceType"
              value={formData.headResidenceType}
              onChange={handleChange}
              errorText={fieldErrors.headResidenceType}
            >
              {RESIDENCE_TYPE_VALUES.map((value) => (
                <option key={value} value={value}>
                  {formatEnumLabel(value)}
                </option>
              ))}
            </FormSelect>
          </>
        )}
      </Flex>
    </BaseModal>
  );
};

export function MoveOutHouseholdModal({ isOpen, onClose, householdData, onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [moveOutDate, setMoveOutDate] = React.useState('');
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setMoveOutDate('');
    setFieldErrors({});
    setSummary(null);
  }, [isOpen, householdData]);

  const handleConfirm = async () => {
    if (!moveOutDate) {
      setFieldErrors({ moveOutDate: 'Ngày chuyển đi là bắt buộc.' });
      return;
    }
    setIsSubmitting(true);
    try {
      const result = await onSubmit({ moveOutDate });
      if (isFormShape(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <ConfirmModal
      isOpen={isOpen}
      onClose={onClose}
      title="Cho hộ gia đình chuyển đi"
      confirmLabel="Xác nhận chuyển đi"
      onConfirm={handleConfirm}
      isConfirming={isSubmitting}
    >
      <Flex direction="column" gap="8px">
        <Text fontSize="sm">
          Cho hộ gia đình {householdData?.id ?? ''} chuyển đi? Mọi nhân
          khẩu còn lại được ghi nhận đã chuyển đi và ngày chuyển đi của hộ
          gia đình được đặt.
        </Text>
        {summary && <FormErrors errors={summary} />}
        <FormInput
          label="Ngày chuyển đi"
          labelColor={textColor}
          showRequired
          type="date"
          name="moveOutDate"
          value={moveOutDate}
          onChange={(e) => {
            setMoveOutDate(e.target.value);
            setFieldErrors((prev) => ({ ...prev, moveOutDate: undefined }));
          }}
          errorText={fieldErrors.moveOutDate}
        />
      </Flex>
    </ConfirmModal>
  );
}

export default HouseholdModal;
