import { Flex, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import { useApartmentFloorsQuery } from 'hooks/admin/useAdminApartments';
import { formatEnumLabel } from 'utils/formatters';
import { APARTMENT_TYPE_VALUES } from './ColumnsData';
import { isFormError } from 'views/admin/residence/ServerTable';

const emptyForm = {
  code: '',
  floor: '',
  areaM2: '',
  type: '',
};

/**
 * Create / edit / view apartment against the target schema in residence.md:
 * {code, floor, areaM2, type: STANDARD|PENTHOUSE}. Status is derived from
 * the active household (residence.md rule 2) — there is NO status field in
 * create/edit; view mode shows the server status read-only. Floor options
 * come from GET /apartments/floors (useApartmentFloorsQuery) when non-empty,
 * with a numeric input fallback. Errors ({fieldErrors,message} returned by
 * the parent's onSubmit) keep the modal open and the entered values intact.
 */
const ApartmentModal = ({ isOpen, onClose, mode, apartmentData, onSubmit }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyForm);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);
  const floorsQuery = useApartmentFloorsQuery();
  const floorOptions = floorsQuery.data || [];

  React.useEffect(() => {
    if (!isOpen) return;
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
    if (mode === 'create') {
      setFormData(emptyForm);
    } else {
      setFormData({
        code: apartmentData?.code || '',
        floor: apartmentData?.floor ?? '',
        areaM2: apartmentData?.areaM2 ?? '',
        type: apartmentData?.type || '',
      });
    }
  }, [isOpen, mode, apartmentData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validate = () => {
    const errors = {};
    if (!String(formData.code).trim()) errors.code = 'Code is required.';
    if (String(formData.floor).trim() === '') {
      errors.floor = 'Floor is required.';
    } else if (
      !Number.isInteger(Number(formData.floor)) ||
      Number(formData.floor) <= 0
    ) {
      errors.floor = 'Floor must be a positive integer.';
    }
    if (String(formData.areaM2).trim() === '') {
      errors.areaM2 = 'Area is required.';
    } else if (
      Number.isNaN(Number(formData.areaM2)) ||
      Number(formData.areaM2) <= 0
    ) {
      errors.areaM2 = 'Area must be greater than 0.';
    }
    if (!formData.type) errors.type = 'Type is required.';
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
      const result = await onSubmit({
        code: String(formData.code).trim(),
        floor: Number(formData.floor),
        areaM2: Number(formData.areaM2),
        type: formData.type,
      });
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

  const readOnly = mode === 'view';
  const title =
    mode === 'create'
      ? 'Create Apartment'
      : mode === 'edit'
        ? 'Edit Apartment'
        : 'Apartment Details';
  const floorValue = String(formData.floor ?? '');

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
              Save
            </ActionButton>
          )}
          <ActionButton
            type="button"
            variant="whiteBrand"
            onClick={onClose}
            ml={3}
          >
            Close
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        <FormInput
          label="Code"
          labelColor={textColor}
          showRequired={!readOnly}
          name="code"
          value={formData.code}
          onChange={handleChange}
          isReadOnly={readOnly}
          errorText={fieldErrors.code}
        />
        {!readOnly && floorOptions.length > 0 ? (
          <FormSelect
            label="Floor"
            labelColor={textColor}
            showRequired
            name="floor"
            value={floorValue}
            onChange={handleChange}
            placeholder="Select floor"
            errorText={fieldErrors.floor}
          >
            {floorOptions.map((floor) => (
              <option key={floor} value={String(floor)}>
                {floor}
              </option>
            ))}
          </FormSelect>
        ) : (
          <FormInput
            label="Floor"
            labelColor={textColor}
            showRequired={!readOnly}
            type="number"
            name="floor"
            value={formData.floor}
            onChange={handleChange}
            isReadOnly={readOnly}
            errorText={fieldErrors.floor}
          />
        )}
        <FormInput
          label="Area (m²)"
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
            label="Type"
            labelColor={textColor}
            showRequired
            name="type"
            value={formData.type}
            onChange={handleChange}
            placeholder="Select type"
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
            label="Type"
            labelColor={textColor}
            name="type"
            value={formatEnumLabel(formData.type)}
            isReadOnly
          />
        )}
        {readOnly && (
          <FormInput
            label="Status"
            labelColor={textColor}
            name="status"
            value={formatEnumLabel(apartmentData?.status)}
            isReadOnly
          />
        )}
      </Flex>
    </BaseModal>
  );
};

export default ApartmentModal;
