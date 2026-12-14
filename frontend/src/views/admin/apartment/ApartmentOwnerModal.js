import {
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
import FormDateInput from 'components/fields/FormDateInput';
import BaseModal from 'components/modals/BaseModal';
import { useApartmentOwnersQuery } from 'hooks/admin/useAdminApartments';
import { parseApiError } from 'services/apiErrors';
import { formatDate } from 'utils/formatters';
import { isFormError } from 'components/tables/ServerTable';

const emptyForm = {
  fullName: '',
  idNumber: '',
  phone: '',
  isPrimary: false,
  fromDate: '',
  toDate: '',
};

const ID_NUMBER_PATTERN = /^\d{12}$/;
const PHONE_PATTERN = /^0\d{9}$/;

/**
 * Apartment owners for one apartment (ADR 0008, M2-16/M2-17): lists owners
 * (?current=true toggle), creates a new ownership row, and edits a row —
 * including closing toDate for a transfer. There is no delete (rule 11).
 * Writes are gated by the parent's canWrite (RESIDENCE_WRITE); ACCOUNTANT
 * sees the list read-only. Server errors keep the form open with its values;
 * marking a new primary demotes the previous primary server-side.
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
  const [editing, setEditing] = React.useState(null);
  const [formData, setFormData] = React.useState(emptyForm);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  const ownersQuery = useApartmentOwnersQuery(isOpen ? apartment?.id : null, {
    current: currentOnly,
  });
  // Bare array in server order (fromDate desc, id desc); preserve as-is.
  const owners = Array.isArray(ownersQuery.data) ? ownersQuery.data : [];

  React.useEffect(() => {
    if (!isOpen) return;
    setCurrentOnly(false);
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
      errors.fullName = 'Họ và tên là bắt buộc.';
    } else if (String(formData.fullName).trim().length > 100) {
      errors.fullName = 'Họ và tên phải tối đa 100 ký tự.';
    }
    const idNumber = String(formData.idNumber || '').trim();
    if (idNumber && !ID_NUMBER_PATTERN.test(idNumber)) {
      errors.idNumber = 'Số CCCD/Định danh phải đúng 12 chữ số.';
    }
    const phone = String(formData.phone || '').trim();
    if (phone && !PHONE_PATTERN.test(phone)) {
      errors.phone = 'Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0.';
    }
    if (!formData.fromDate) errors.fromDate = 'Ngày bắt đầu là bắt buộc.';
    if (
      formData.toDate &&
      formData.fromDate &&
      formData.toDate < formData.fromDate
    ) {
      errors.toDate = 'Ngày kết thúc phải vào hoặc sau ngày bắt đầu.';
    }
    return errors;
  };

  const buildPayload = () =>
    editing
      ? {
          fullName: String(formData.fullName).trim(),
          idNumber: String(formData.idNumber || '').trim(),
          phone: String(formData.phone || '').trim(),
          isPrimary: Boolean(formData.isPrimary),
          fromDate: formData.fromDate,
          toDate: formData.toDate || '',
        }
      : {
          fullName: String(formData.fullName).trim(),
          idNumber: String(formData.idNumber || '').trim(),
          phone: String(formData.phone || '').trim(),
          isPrimary: Boolean(formData.isPrimary),
          fromDate: formData.fromDate,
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
      title={`Chủ sở hữu căn hộ${apartment?.code ? ` — ${apartment.code}` : ''}`}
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
        {ownersQuery.isLoading ? (
          <Text fontSize="sm">Đang tải danh sách chủ sở hữu…</Text>
        ) : ownersQuery.error ? (
          <FormErrors errors={parseApiError(ownersQuery.error).message} />
        ) : owners.length === 0 ? (
          <Text fontSize="sm">Không tìm thấy chủ sở hữu nào.</Text>
        ) : (
          <>
          <Table variant="simple" color="gray.500" size="sm" mb="12px">
            <Thead>
              <Tr>
                <Th>Họ và tên</Th>
                <Th>Số điện thoại</Th>
                <Th>Chính</Th>
                <Th>Từ</Th>
                <Th>Đến</Th>
                {canWrite && <Th>Thao tác</Th>}
              </Tr>
            </Thead>
            <Tbody>
              {owners.map((owner) => (
                <Tr key={owner.id}>
                  <Td fontSize="sm">{owner.fullName}</Td>
                  <Td fontSize="sm">{owner.phone || '—'}</Td>
                  <Td fontSize="sm">{owner.isPrimary ? 'Có' : 'Không'}</Td>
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
                        isDisabled={Boolean(owner.toDate)}
                        title={
                          owner.toDate
                            ? 'Không thể sửa chủ sở hữu đã kết thúc'
                            : undefined
                        }
                      >
                        Sửa
                      </ActionButton>
                      {owner.toDate && (
                        <Text fontSize="xs">Đã kết thúc</Text>
                      )}
                    </Td>
                  )}
                </Tr>
              ))}
            </Tbody>
          </Table>
          </>
        )}

        <Checkbox
          name="currentOnly"
          isChecked={currentOnly}
          onChange={(e) => {
            setCurrentOnly(e.target.checked);
          }}
          mb="8px"
        >
          <Text fontSize="sm" color={textColor}>
            Chỉ chủ sở hữu hiện tại
          </Text>
        </Checkbox>

        {canWrite && (
          <>
            <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">
              {editing ? 'Sửa chủ sở hữu' : 'Chủ sở hữu mới'}
            </Text>
            <FormInput
              label="Họ và tên"
              labelColor={textColor}
              showRequired
              name="fullName"
              value={formData.fullName}
              onChange={handleChange}
              errorText={fieldErrors.fullName}
            />
            <FormInput
              label="Số điện thoại"
              labelColor={textColor}
              name="phone"
              value={formData.phone}
              onChange={handleChange}
              errorText={fieldErrors.phone}
            />
            <FormInput
              label="Số CCCD/Định danh"
              labelColor={textColor}
              name="idNumber"
              value={formData.idNumber}
              onChange={handleChange}
              errorText={fieldErrors.idNumber}
            />
            <Checkbox
              name="isPrimary"
              isChecked={Boolean(formData.isPrimary)}
              onChange={handleChange}
              mb="16px"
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
              value={formData.fromDate}
              onChange={handleChange}
              errorText={fieldErrors.fromDate}
            />
            {editing && (
              <FormDateInput
                label="Ngày kết thúc"
                labelColor={textColor}
                name="toDate"
                value={formData.toDate}
                onChange={handleChange}
                errorText={fieldErrors.toDate}
              />
            )}
            {editing && (
              <ActionButton
                type="button"
                variant="whiteBrand"
                onClick={cancelEdit}
              >
                Hủy sửa
              </ActionButton>
            )}
          </>
        )}
      </Flex>
    </BaseModal>
  );
};

export default ApartmentOwnerModal;
