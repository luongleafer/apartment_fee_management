import { Button, Checkbox, Flex, Text, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormDateInput from 'components/fields/FormDateInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import { formatEnumLabel } from 'utils/formatters';
import { APARTMENT_TYPE_VALUES } from './ColumnsData';
import { isFormError } from 'components/tables/ServerTable';

const emptyForm = {
  code: '',
  floor: '',
  areaM2: '',
  type: '',
};

const emptyOwner = (isPrimary = false) => ({
  fullName: '',
  idNumber: '',
  phone: '',
  isPrimary,
  fromDate: '',
});

const CODE_PATTERN = /^[A-Z0-9-]{1,10}$/;
const ID_NUMBER_PATTERN = /^\d{12}$/;
const PHONE_PATTERN = /^0\d{9}$/;

/**
 * Create / edit / view apartment. Create posts {code,floor,areaM2,type,owners}
 * (owners with exactly one primary); edit posts only {code,floor,areaM2,type}
 * and never shows/sends owners. Status is derived — no status field in
 * create/edit; view shows server status read-only. Floor is always a numeric
 * input here (FilterModal keeps its floors select).
 */
const ApartmentModal = ({ isOpen, onClose, mode, apartmentData, onSubmit }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyForm);
  const [owners, setOwners] = React.useState(() => [emptyOwner(true)]);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [ownerFieldErrors, setOwnerFieldErrors] = React.useState([]);
  const [ownersError, setOwnersError] = React.useState(null);
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFieldErrors({});
    setOwnerFieldErrors([]);
    setOwnersError(null);
    setSummary(null);
    setIsSubmitting(false);
    if (mode === 'create') {
      setFormData(emptyForm);
      setOwners([emptyOwner(true)]);
    } else {
      setFormData({
        code: apartmentData?.code || '',
        floor: apartmentData?.floor ?? '',
        areaM2: apartmentData?.areaM2 ?? '',
        type: apartmentData?.type || '',
      });
      setOwners([emptyOwner(true)]);
    }
  }, [isOpen, mode, apartmentData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleOwnerChange = (index) => (e) => {
    const { name, value, type, checked } = e.target;
    setOwners((prev) =>
      prev.map((owner, i) =>
        i === index
          ? { ...owner, [name]: type === 'checkbox' ? checked : value }
          : owner,
      ),
    );
    setOwnerFieldErrors((prev) =>
      prev.map((errs, i) => (i === index ? { ...errs, [name]: undefined } : errs)),
    );
  };

  const addOwner = () => {
    setOwners((prev) => [...prev, emptyOwner(false)]);
    setOwnerFieldErrors((prev) => [...prev, {}]);
  };

  const removeOwner = (index) => {
    setOwners((prev) => prev.filter((_, i) => i !== index));
    setOwnerFieldErrors((prev) => prev.filter((_, i) => i !== index));
  };

  const validate = () => {
    const errors = {};
    const code = String(formData.code).trim();
    if (!code) errors.code = 'Mã căn hộ là bắt buộc.';
    else if (!CODE_PATTERN.test(code.toUpperCase()))
      errors.code = 'Mã căn hộ phải tối đa 10 ký tự, chỉ gồm chữ không dấu, chữ số và dấu gạch ngang.';
    if (String(formData.floor).trim() === '') {
      errors.floor = 'Tầng là bắt buộc.';
    } else if (
      !Number.isInteger(Number(formData.floor)) ||
      Number(formData.floor) <= 0
    ) {
      errors.floor = 'Tầng phải là số nguyên dương.';
    }
    if (String(formData.areaM2).trim() === '') {
      errors.areaM2 = 'Diện tích là bắt buộc.';
    } else if (
      Number.isNaN(Number(formData.areaM2)) ||
      Number(formData.areaM2) <= 0
    ) {
      errors.areaM2 = 'Diện tích phải lớn hơn 0.';
    } else if (!/^\d{1,6}(\.\d{1,2})?$/.test(String(formData.areaM2).trim())) {
      errors.areaM2 = 'Diện tích phải có tối đa 2 chữ số thập phân.';
    }
    if (!formData.type) errors.type = 'Loại là bắt buộc.';
    return errors;
  };

  const validateOwners = () => {
    const errors = owners.map(() => ({}));
    let ownersMsg = null;
    if (owners.length === 0) {
      ownersMsg = 'Căn hộ phải có ít nhất một chủ sở hữu.';
    }
    const primaryCount = owners.filter((o) => o.isPrimary).length;
    if (owners.length > 0 && primaryCount !== 1) {
      ownersMsg = 'Phải có đúng một chủ sở hữu chính.';
    }
    owners.forEach((owner, i) => {
      if (!String(owner.fullName).trim()) errors[i].fullName = 'Họ và tên là bắt buộc.';
      else if (String(owner.fullName).trim().length > 100)
        errors[i].fullName = 'Họ và tên phải tối đa 100 ký tự.';
      const idNumber = String(owner.idNumber || '').trim();
      if (idNumber && !ID_NUMBER_PATTERN.test(idNumber))
        errors[i].idNumber = 'Số CCCD/Định danh phải đúng 12 chữ số.';
      const phone = String(owner.phone || '').trim();
      if (phone && !PHONE_PATTERN.test(phone))
        errors[i].phone = 'Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0.';
      if (!owner.fromDate) errors[i].fromDate = 'Ngày bắt đầu là bắt buộc.';
    });
    return { errors, ownersMsg };
  };

  const applyServerErrors = (result) => {
    const top = {};
    const perOwner = owners.map(() => ({}));
    let ownersMsg = null;
    Object.entries(result.fieldErrors || {}).forEach(([field, message]) => {
      const match = field.match(/^owners\[(\d+)\]\.(\w+)$/);
      if (match) {
        const idx = Number(match[1]);
        while (perOwner.length <= idx) perOwner.push({});
        perOwner[idx][match[2]] = message;
      } else if (field === 'owners') {
        ownersMsg = message;
      } else {
        top[field] = message;
      }
    });
    setFieldErrors(top);
    setOwnerFieldErrors(perOwner);
    setOwnersError(ownersMsg);
    setSummary(result.message || null);
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validate();
    let ownerErrors = [];
    let ownersMsg = null;
    if (mode === 'create') {
      const result = validateOwners();
      ownerErrors = result.errors;
      ownersMsg = result.ownersMsg;
    }
    if (Object.keys(errors).length > 0 || ownerErrors.some((errs) => Object.values(errs).some(Boolean)) || ownersMsg) {
      setFieldErrors(errors);
      setOwnerFieldErrors(ownerErrors);
      setOwnersError(ownersMsg);
      return;
    }
    setIsSubmitting(true);
    try {
      const base = {
        code: String(formData.code).trim(),
        floor: Number(formData.floor),
        areaM2: Number(formData.areaM2),
        type: formData.type,
      };
      const payload =
        mode === 'create'
          ? {
              ...base,
              owners: owners.map((owner) => ({
                fullName: String(owner.fullName).trim(),
                idNumber: String(owner.idNumber || '').trim(),
                phone: String(owner.phone || '').trim(),
                isPrimary: Boolean(owner.isPrimary),
                fromDate: owner.fromDate,
              })),
            }
          : base;
      const result = await onSubmit(payload);
      if (isFormError(result)) {
        applyServerErrors(result);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const readOnly = mode === 'view';
  const title =
    mode === 'create'
      ? 'Tạo căn hộ'
      : mode === 'edit'
        ? 'Sửa căn hộ'
        : 'Chi tiết căn hộ';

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
            <ActionButton
              type="submit"
              isLoading={isSubmitting}
              isDisabled={isSubmitting}
            >
              Lưu
            </ActionButton>
          )}
          <ActionButton
            type="button"
            variant="whiteBrand"
            onClick={onClose}
            ml={3}
          >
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
          name="code"
          value={formData.code}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.code}
        />
        <FormInput
          label="Tầng"
          labelColor={textColor}
          showRequired={!readOnly}
          type="number"
          name="floor"
          value={formData.floor}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.floor}
        />
        <FormInput
          label="Diện tích (m²)"
          labelColor={textColor}
          showRequired={!readOnly}
          type="number"
          name="areaM2"
          value={formData.areaM2}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.areaM2}
        />
        {!readOnly ? (
          <FormSelect
            label="Loại"
            labelColor={textColor}
            showRequired
            name="type"
            value={formData.type}
            onChange={handleChange}
            placeholder="Chọn loại"
            errorText={fieldErrors.type}
          >
            {APARTMENT_TYPE_VALUES.map((value) => (
              <option key={value} value={value}>
                {formatEnumLabel(value)}
              </option>
            ))}
          </FormSelect>
        ) : (
          <FormInput
            label="Loại"
            labelColor={textColor}
            name="type"
            value={formatEnumLabel(formData.type)}
            isReadOnly
          />
        )}
        {readOnly && (
          <FormInput
            label="Trạng thái"
            labelColor={textColor}
            name="status"
            value={formatEnumLabel(apartmentData?.status)}
            isReadOnly
          />
        )}
        {mode === 'create' && (
          <>
            <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">
              Chủ sở hữu
            </Text>
            {ownersError && <FormErrors errors={ownersError} />}
            {owners.map((owner, index) => (
              <Flex key={index} direction="column" gap="4px" mb="12px">
                <Text fontSize="sm" fontWeight="600">
                  Chủ sở hữu {index + 1}
                </Text>
                <FormInput
                  label="Họ và tên"
                  labelColor={textColor}
                  showRequired
                  name="fullName"
                  value={owner.fullName}
                  onChange={handleOwnerChange(index)}
                  errorText={ownerFieldErrors[index]?.fullName}
                />
                <FormInput
                  label="Số CCCD/Định danh"
                  labelColor={textColor}
                  name="idNumber"
                  value={owner.idNumber}
                  onChange={handleOwnerChange(index)}
                  errorText={ownerFieldErrors[index]?.idNumber}
                />
                <FormInput
                  label="Số điện thoại"
                  labelColor={textColor}
                  name="phone"
                  value={owner.phone}
                  onChange={handleOwnerChange(index)}
                  errorText={ownerFieldErrors[index]?.phone}
                />
                <Checkbox
                  name="isPrimary"
                  isChecked={Boolean(owner.isPrimary)}
                  onChange={handleOwnerChange(index)}
                  mb="8px"
                >
                  <Text fontSize="sm" color={textColor}>
                    Đại diện chính (thông báo phí)
                  </Text>
                </Checkbox>
                <FormDateInput
                  label="Ngày bắt đầu"
                  labelColor={textColor}
                  showRequired
                  name="fromDate"
                  value={owner.fromDate}
                  onChange={handleOwnerChange(index)}
                  errorText={ownerFieldErrors[index]?.fromDate}
                />
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={() => removeOwner(index)}
                  isDisabled={owners.length <= 1}
                >
                  Xóa chủ sở hữu
                </Button>
              </Flex>
            ))}
            <Button
              type="button"
              size="sm"
              variant="outline"
              onClick={addOwner}
            >
              Thêm chủ sở hữu
            </Button>
          </>
        )}
      </Flex>
    </BaseModal>
  );
};

export default ApartmentModal;
