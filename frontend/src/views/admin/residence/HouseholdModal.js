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
      errors.apartmentId = 'Apartment is required.';
    }
    if (!formData.moveInDate) errors.moveInDate = 'Move-in date is required.';
    if (
      formData.moveOutDate &&
      formData.moveInDate &&
      formData.moveOutDate < formData.moveInDate
    ) {
      errors.moveOutDate = 'Move-out date must be on or after move-in date.';
    }
    if (mode === 'create') {
      if (!formData.headFullName.trim()) {
        errors.headFullName = 'Head full name is required.';
      }
      if (!formData.headDateOfBirth) {
        errors.headDateOfBirth = 'Head date of birth is required.';
      }
      if (!formData.headGender.trim()) {
        errors.headGender = 'Head gender is required.';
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
      ? 'Create Household'
      : mode === 'edit'
        ? 'Edit Household'
        : 'Household Details';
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
              Save
            </ActionButton>
          )}
          <ActionButton type="button" variant="whiteBrand" onClick={onClose} ml={3}>
            Close
          </ActionButton>
        </>
      }
    >
      <Flex direction="column" gap="4px">
        {summary && <FormErrors errors={summary} />}
        <FormInput
          label="Apartment ID"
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
          label="Move In Date"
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
            label="Move Out Date"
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
              Head of Household
            </Text>
            <FormInput
              label="Head Full Name"
              labelColor={textColor}
              showRequired
              name="headFullName"
              value={formData.headFullName}
              onChange={handleChange}
              errorText={fieldErrors.headFullName}
            />
            <FormInput
              label="Head Date of Birth"
              labelColor={textColor}
              showRequired
              type="date"
              name="headDateOfBirth"
              value={formData.headDateOfBirth}
              onChange={handleChange}
              errorText={fieldErrors.headDateOfBirth}
            />
            <FormInput
              label="Head Gender"
              labelColor={textColor}
              showRequired
              name="headGender"
              value={formData.headGender}
              onChange={handleChange}
              errorText={fieldErrors.headGender}
            />
            <FormInput
              label="Head ID Number"
              labelColor={textColor}
              name="headIdNumber"
              value={formData.headIdNumber}
              onChange={handleChange}
              errorText={fieldErrors.headIdNumber}
            />
            <FormInput
              label="Head Relation"
              labelColor={textColor}
              name="headRelationToHead"
              value="HEAD"
              isReadOnly
            />
            <FormSelect
              label="Head Residence Type"
              labelColor={textColor}
              showRequired
              name="headResidenceType"
              value={formData.headResidenceType}
              onChange={handleChange}
              errorText={fieldErrors.headResidenceType}
            >
              {RESIDENCE_TYPE_VALUES.map((value) => (
                <option key={value} value={value}>
                  {value}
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
      setFieldErrors({ moveOutDate: 'Move-out date is required.' });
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
      title="Move Out Household"
      confirmLabel="Confirm move-out"
      onConfirm={handleConfirm}
      isConfirming={isSubmitting}
    >
      <Flex direction="column" gap="8px">
        <Text fontSize="sm">
          Move out household {householdData?.id ?? ''}? Every remaining
          resident is recorded as moved out and the household move-out date
          is set.
        </Text>
        {summary && <FormErrors errors={summary} />}
        <FormInput
          label="Move Out Date"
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
