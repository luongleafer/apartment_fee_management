import { Flex, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormDateInput from 'components/fields/FormDateInput';
import FormInput from 'components/fields/FormInput';
import BaseModal from 'components/modals/BaseModal';
import { isFormError } from 'components/tables/ServerTable';

const emptyForm = {
  residentId: '',
  fromDate: '',
  toDate: '',
  destination: '',
  reason: '',
};

// Client validation: toDate must be on/after fromDate (residence.md
// temp_residence/temp_absence tables). Overlap (409 CONFLICT) is a server
// rule surfaced via parseApiError by the parent, keeping the form open.
export function validateTempStay(form = {}) {
  const errors = {};
  if (!String(form.residentId ?? '').trim()) {
    errors.residentId = 'Nhân khẩu là bắt buộc.';
  }
  if (!form.fromDate) errors.fromDate = 'Ngày bắt đầu là bắt buộc.';
  if (!form.toDate) errors.toDate = 'Ngày kết thúc là bắt buộc.';
  if (form.fromDate && form.toDate && form.toDate < form.fromDate) {
    errors.toDate = 'Ngày kết thúc phải vào hoặc sau ngày bắt đầu.';
  }
  return errors;
}

export default function TempModal({ isOpen, onClose, kind = 'residence', onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyForm);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFormData(emptyForm);
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
  }, [isOpen, kind]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validateTempStay(formData);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setIsSubmitting(true);
    try {
      const result = await onSubmit(formData);
      if (isFormError(result)) {
        // 409 CONFLICT (overlap) lands here as the server message; the
        // form stays open with its values intact.
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const isAbsence = kind === 'absence';

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={isAbsence ? 'Tạo tạm vắng' : 'Tạo tạm trú'}
      size="2xl"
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
        <FormInput
          label="Mã nhân khẩu"
          labelColor={textColor}
          showRequired
          type="number"
          name="residentId"
          value={formData.residentId}
          onChange={handleChange}
          errorText={fieldErrors.residentId}
        />
        <FormDateInput
          label="Ngày bắt đầu"
          labelColor={textColor}
          showRequired
          name="fromDate"
          value={formData.fromDate}
          onChange={handleChange}
          errorText={fieldErrors.fromDate}
        />
        <FormDateInput
          label="Ngày kết thúc"
          labelColor={textColor}
          showRequired
          name="toDate"
          value={formData.toDate}
          onChange={handleChange}
          errorText={fieldErrors.toDate}
        />
        {isAbsence && (
          <FormInput
            label="Nơi đến"
            labelColor={textColor}
            name="destination"
            value={formData.destination}
            onChange={handleChange}
            errorText={fieldErrors.destination}
          />
        )}
        <FormInput
          label="Lý do"
          labelColor={textColor}
          name="reason"
          value={formData.reason}
          onChange={handleChange}
          errorText={fieldErrors.reason}
        />
      </Flex>
    </BaseModal>
  );
}
