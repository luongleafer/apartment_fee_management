import {
  Button,
  Checkbox,
  Flex,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
  useColorModeValue,
} from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import BaseModal from 'components/modals/BaseModal';
import { useApartmentOwnersQuery } from 'hooks/admin/useAdminApartments';
import { parseApiError } from 'services/apiErrors';
import { getPageRange } from 'services/pagination';
import { formatDate } from 'utils/formatters';
import { isFormError } from 'components/tables/ServerTable';

const emptyForm = {
  fullName: '',
  idNumber: '',
  phone: '',
  residentId: '',
  isPrimary: false,
  fromDate: '',
  toDate: '',
};

/**
 * Apartment owners for one apartment (ADR 0008, M2-16/M2-17): lists owners
 * (?current=true toggle), creates a new ownership row, and edits a row —
 * including closing toDate for a transfer. There is no delete (rule 11).
 * Writes are gated by the parent's canWrite (RESIDENCE_WRITE); ACCOUNTANT
 * sees the list read-only. Server errors (e.g. 409 for a second current
 * primary) keep the form open with its values.
 */
const ApartmentOwnerModal = ({
  isOpen,
  onClose,
  apartment,
  canWrite = false,
  onCreate,
  onUpdate,
}) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [currentOnly, setCurrentOnly] = React.useState(false);
  const [page, setPage] = React.useState(0);
  const [editing, setEditing] = React.useState(null);
  const [formData, setFormData] = React.useState(emptyForm);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  const ownersQuery = useApartmentOwnersQuery(isOpen ? apartment?.id : null, {
    current: currentOnly,
    page,
    size: 20,
  });
  const owners = ownersQuery.data?.content || [];
  const pageMeta = ownersQuery.data;
  const totalPages = pageMeta?.totalPages ?? 0;
  const totalElements = pageMeta?.totalElements ?? owners.length;
  const { from, to } = getPageRange({
    page: pageMeta?.page ?? page,
    size: pageMeta?.size ?? 20,
    totalElements,
  });

  React.useEffect(() => {
    if (!isOpen) return;
    setCurrentOnly(false);
    setPage(0);
    setEditing(null);
    setFormData(emptyForm);
    setFieldErrors({});
    setSummary(null);
    setIsSubmitting(false);
  }, [isOpen, apartment?.id]);

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    setFormData((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value,
    }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const startEdit = (owner) => {
    setEditing(owner);
    setFieldErrors({});
    setSummary(null);
    setFormData({
      fullName: owner.fullName || '',
      idNumber: owner.idNumber || '',
      phone: owner.phone || '',
      residentId: owner.residentId ?? '',
      isPrimary: Boolean(owner.isPrimary),
      fromDate: owner.fromDate || '',
      toDate: owner.toDate || '',
    });
  };

  const cancelEdit = () => {
    setEditing(null);
    setFormData(emptyForm);
    setFieldErrors({});
    setSummary(null);
  };

  const validate = () => {
    const errors = {};
    if (!String(formData.fullName).trim()) {
      errors.fullName = 'Full name is required.';
    }
    if (!formData.fromDate) errors.fromDate = 'From date is required.';
    if (
      formData.toDate &&
      formData.fromDate &&
      formData.toDate < formData.fromDate
    ) {
      errors.toDate = 'To date must be on or after from date.';
    }
    return errors;
  };

  const buildPayload = () => ({
    fullName: String(formData.fullName).trim(),
    idNumber: String(formData.idNumber || '').trim(),
    phone: String(formData.phone || '').trim(),
    residentId: formData.residentId,
    isPrimary: Boolean(formData.isPrimary),
    fromDate: formData.fromDate,
    toDate: formData.toDate || '',
  });

  const handleSubmit = async (e) => {
    if (e) e.preventDefault();
    const errors = validate();
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setIsSubmitting(true);
    try {
      const result = editing
        ? await onUpdate({ id: editing.id, payload: buildPayload() })
        : await onCreate({
            apartmentId: apartment?.id,
            payload: buildPayload(),
          });
      if (isFormError(result)) {
        setFieldErrors(result.fieldErrors || {});
        setSummary(result.message || null);
      } else {
        cancelEdit();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={`Apartment Owners${apartment?.code ? ` — ${apartment.code}` : ''}`}
      size="3xl"
      formProps={{ onSubmit: handleSubmit }}
      footer={
        <>
          {canWrite && (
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
        {ownersQuery.isLoading ? (
          <Text fontSize="sm">Loading owners…</Text>
        ) : ownersQuery.error ? (
          <FormErrors errors={parseApiError(ownersQuery.error).message} />
        ) : owners.length === 0 ? (
          <Text fontSize="sm">No owners found.</Text>
        ) : (
          <>
          <Table variant="simple" color="gray.500" size="sm" mb="12px">
            <Thead>
              <Tr>
                <Th>Full Name</Th>
                <Th>Phone</Th>
                <Th>Primary</Th>
                <Th>From</Th>
                <Th>To</Th>
                {canWrite && <Th>Actions</Th>}
              </Tr>
            </Thead>
            <Tbody>
              {owners.map((owner) => (
                <Tr key={owner.id}>
                  <Td fontSize="sm">{owner.fullName}</Td>
                  <Td fontSize="sm">{owner.phone || '—'}</Td>
                  <Td fontSize="sm">{owner.isPrimary ? 'Yes' : 'No'}</Td>
                  <Td fontSize="sm">{formatDate(owner.fromDate) || '—'}</Td>
                  <Td fontSize="sm">
                    {owner.toDate ? formatDate(owner.toDate) : '—'}
                  </Td>
                  {canWrite && (
                    <Td fontSize="sm">
                      <ActionButton
                        type="button"
                        size="xs"
                        variant="whiteBrand"
                        onClick={() => startEdit(owner)}
                      >
                        Edit
                      </ActionButton>
                    </Td>
                  )}
                </Tr>
              ))}
            </Tbody>
          </Table>
          <Flex justifyContent="center" align="center" gap="8px" mt={4} mb={4} flexWrap="wrap">
            <Text fontSize="sm" color={textColor}>
              {totalElements === 0 ? '0 of 0' : `${from}–${to} of ${totalElements}`}
            </Text>
            <Button
              type="button"
              onClick={() => setPage((p) => Math.max(p - 1, 0))}
              isDisabled={page <= 0}
              size="sm"
              variant="outline"
            >
              Previous
            </Button>
            <Button
              type="button"
              onClick={() =>
                setPage((p) => Math.min(p + 1, Math.max(totalPages - 1, 0)))
              }
              isDisabled={totalPages === 0 || page >= totalPages - 1}
              size="sm"
              variant="outline"
            >
              Next
            </Button>
          </Flex>
          </>
        )}

        <Checkbox
          name="currentOnly"
          isChecked={currentOnly}
          onChange={(e) => {
            setCurrentOnly(e.target.checked);
            setPage(0);
          }}
          mb="8px"
        >
          <Text fontSize="sm" color={textColor}>
            Current owners only
          </Text>
        </Checkbox>

        {canWrite && (
          <>
            <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">
              {editing ? 'Edit Owner' : 'New Owner'}
            </Text>
            <FormInput
              label="Full Name"
              labelColor={textColor}
              showRequired
              name="fullName"
              value={formData.fullName}
              onChange={handleChange}
              errorText={fieldErrors.fullName}
            />
            <FormInput
              label="Phone"
              labelColor={textColor}
              name="phone"
              value={formData.phone}
              onChange={handleChange}
              errorText={fieldErrors.phone}
            />
            <FormInput
              label="ID Number"
              labelColor={textColor}
              name="idNumber"
              value={formData.idNumber}
              onChange={handleChange}
              errorText={fieldErrors.idNumber}
            />
            <FormInput
              label="Resident ID"
              labelColor={textColor}
              type="number"
              name="residentId"
              value={formData.residentId}
              onChange={handleChange}
              errorText={fieldErrors.residentId}
            />
            <Checkbox
              name="isPrimary"
              isChecked={Boolean(formData.isPrimary)}
              onChange={handleChange}
              mb="16px"
            >
              <Text fontSize="sm" color={textColor}>
                Primary representative (fee notices)
              </Text>
            </Checkbox>
            <FormInput
              label="From Date"
              labelColor={textColor}
              showRequired
              type="date"
              name="fromDate"
              value={formData.fromDate}
              onChange={handleChange}
              errorText={fieldErrors.fromDate}
            />
            <FormInput
              label="To Date"
              labelColor={textColor}
              type="date"
              name="toDate"
              value={formData.toDate}
              onChange={handleChange}
              errorText={fieldErrors.toDate}
            />
            {editing && (
              <ActionButton
                type="button"
                variant="whiteBrand"
                onClick={cancelEdit}
              >
                Cancel edit
              </ActionButton>
            )}
          </>
        )}
      </Flex>
    </BaseModal>
  );
};

export default ApartmentOwnerModal;
