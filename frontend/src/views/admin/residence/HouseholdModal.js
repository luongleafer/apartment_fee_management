import { Button, Flex, Text, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import ConfirmModal from 'components/modals/ConfirmModal';
import { GENDER_VALUES, NON_HEAD_RELATION_VALUES, RESIDENCE_TYPE_VALUES } from './ColumnsData';
import { isFormError } from 'components/tables/ServerTable';
import { formatDate, formatEnumLabel } from 'utils/formatters';

const emptyCreate = {
  apartmentId: '',
  moveInDate: '',
  note: '',
  headMode: 'new',
  headFullName: '',
  headDateOfBirth: '',
  headGender: 'MALE',
  headIdNumber: '',
  headResidenceType: 'PERMANENT',
  headTempFromDate: '',
  headTempToDate: '',
  headTempReason: '',
  headExistingResidentId: '',
  headExistingResidenceType: '',
  newHeadResidentId: '',
  newHeadRelations: [],
};

function isFormShape(result) {
  return isFormError(result);
}

// Map nested backend validation paths (CreateHouseholdRequest/HeadRequest/
// NewHeadRequest/RelationItem/TemporaryResidenceInput) to form keys.
// Returns null for paths with no form field (kept as summary fallback).
export function mapHouseholdServerField(field, headMode) {
  if (!field) return null;
  if (['apartmentId', 'moveInDate', 'note'].includes(field)) return field;
  const relationMatch = field.match(/^(?:head\.)?newHead\.relations\[(\d+)\]\.(\w+)$/);
  if (relationMatch) return `newHeadRelations[${relationMatch[1]}].${relationMatch[2]}`;
  if (/^(?:head\.)?newHead\.relations$/.test(field)) return 'newHeadRelations';
  if (/^(?:head\.)?newHead\.residentId$/.test(field)) return 'newHeadResidentId';
  const topRelationMatch = field.match(/^relations\[(\d+)\]\.(\w+)$/);
  if (topRelationMatch) return `newHeadRelations[${topRelationMatch[1]}].${topRelationMatch[2]}`;
  if (field === 'relations') return 'newHeadRelations';
  const tempMatch = field.match(/^(?:head\.)?temporaryResidence\.(\w+)$/);
  if (tempMatch) {
    const suffix = { fromDate: 'TempFromDate', toDate: 'TempToDate', reason: 'TempReason' }[tempMatch[1]];
    return suffix ? `head${suffix}` : null;
  }
  const headMatch = field.match(/^head\.(\w+)$/);
  if (headMatch) {
    const sub = headMatch[1];
    // Mode-aware: a key whose input is not rendered in the current head mode
    // must stay unmapped so the summary fallback surfaces it instead.
    if (sub === 'residentId') return headMode === 'existing' ? 'headExistingResidentId' : null;
    if (sub === 'residenceType') return headMode === 'existing' ? 'headExistingResidenceType' : 'headResidenceType';
    if (headMode === 'existing') return null;
    const key = { fullName: 'headFullName', dateOfBirth: 'headDateOfBirth', gender: 'headGender', idNumber: 'headIdNumber' }[sub];
    return key || null;
  }
  return null;
}

function applyHouseholdServerErrors(result, headMode) {
  const mapped = {};
  const unmappedMessages = [];
  Object.entries(result.fieldErrors || {}).forEach(([field, message]) => {
    const key = mapHouseholdServerField(field, headMode);
    if (key) mapped[key] = message;
    else unmappedMessages.push(message);
  });
  return {
    fieldErrors: mapped,
    summary: result.message || (unmappedMessages.length ? unmappedMessages.join(' | ') : null),
  };
}

/**
 * Create / edit / view household per docs/knowledge-base/modules/residence.md.
 * - create: {apartmentId, moveInDate, note?, head} — head is a new person
 *   or an existing residentId (+optional newHead with full relations).
 * - edit: {moveInDate} only.
 * Errors keep the modal open with values intact.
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
      });
    }
  }, [isOpen, mode, householdData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const setRelationRow = (idx, key, value) =>
    setFormData((prev) => ({
      ...prev,
      newHeadRelations: prev.newHeadRelations.map((r, i) => (i === idx ? { ...r, [key]: value } : r)),
    }));

  const validate = () => {
    const errors = {};
    if (!String(formData.apartmentId).trim()) {
      errors.apartmentId = 'Căn hộ là bắt buộc.';
    }
    if (!formData.moveInDate) errors.moveInDate = 'Ngày chuyển đến là bắt buộc.';
    if (mode === 'create') {
      if (formData.headMode === 'existing') {
        if (!String(formData.headExistingResidentId).trim()) {
          errors.headExistingResidentId = 'Mã nhân khẩu chủ hộ là bắt buộc.';
        }
        // residenceType is required when reactivating a MOVED_OUT resident
        // and whenever a temporary stay is supplied (TEMPORARY + toDate).
        if (formData.headExistingResidenceType === 'TEMPORARY' && !formData.headTempToDate) {
          errors.headTempToDate = 'Ngày kết thúc tạm trú là bắt buộc.';
        }
      } else {
        if (!formData.headFullName.trim()) errors.headFullName = 'Họ và tên chủ hộ là bắt buộc.';
        if (!formData.headDateOfBirth) errors.headDateOfBirth = 'Ngày sinh của chủ hộ là bắt buộc.';
        if (!formData.headGender) errors.headGender = 'Giới tính của chủ hộ là bắt buộc.';
        if (formData.headResidenceType === 'TEMPORARY' && !formData.headTempToDate) {
          errors.headTempToDate = 'Ngày kết thúc tạm trú là bắt buộc.';
        }
      }
      if (String(formData.newHeadResidentId || '').trim()) {
        formData.newHeadRelations.forEach((row, i) => {
          if (!String(row.residentId || '').trim() || !row.relationToHead || row.relationToHead === 'HEAD') {
            errors[`newHeadRelation${i}`] = 'Quan hệ phải đúng nhân khẩu còn lại và không phải Chủ hộ.';
          }
        });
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
        const applied = applyHouseholdServerErrors(result, formData.headMode);
        setFieldErrors(applied.fieldErrors);
        setSummary(applied.summary);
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
  const showTemp = formData.headResidenceType === 'TEMPORARY';

  const tempFields = (prefix) => (
    <>
      <FormInput label="Ngày bắt đầu tạm trú" labelColor={textColor} type="date" name={`${prefix}TempFromDate`} value={formData[`${prefix}TempFromDate`]} onChange={handleChange} errorText={fieldErrors[`${prefix}TempFromDate`]} />
      <FormInput label="Ngày kết thúc tạm trú" labelColor={textColor} showRequired type="date" name={`${prefix}TempToDate`} value={formData[`${prefix}TempToDate`]} onChange={handleChange} errorText={fieldErrors[`${prefix}TempToDate`]} />
      <FormInput label="Lý do tạm trú" labelColor={textColor} name={`${prefix}TempReason`} value={formData[`${prefix}TempReason`]} onChange={handleChange} errorText={fieldErrors[`${prefix}TempReason`]} />
    </>
  );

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
        {readOnly ? (
          <>
            <Text fontSize="sm">Căn hộ: {householdData?.apartmentCode ?? householdData?.apartmentId ?? ''}</Text>
            <Text fontSize="sm">Chủ hộ: {householdData?.head?.fullName ?? '—'}</Text>
            <Text fontSize="sm">Số nhân khẩu đang ở: {householdData?.activeMemberCount ?? 0}</Text>
            <Text fontSize="sm">Ngày chuyển đến: {formatDate(householdData?.moveInDate) || '—'}</Text>
            <Text fontSize="sm">Ngày chuyển đi: {formatDate(householdData?.moveOutDate) || '—'}</Text>
            {(householdData?.members || []).map((m) => (
              <Text key={m.id} fontSize="sm">
                {m.fullName} — {formatEnumLabel(m.relationToHead)}
              </Text>
            ))}
          </>
        ) : (
          <>
            <FormInput
              label="Mã căn hộ"
              labelColor={textColor}
              showRequired={mode === 'create'}
              type="number"
              name="apartmentId"
              value={formData.apartmentId}
              onChange={handleChange}
              isReadOnly={mode === 'edit'}
              isDisabled={mode === 'edit'}
              errorText={fieldErrors.apartmentId}
            />
            <FormInput
              label="Ngày chuyển đến"
              labelColor={textColor}
              showRequired
              type="date"
              name="moveInDate"
              value={formData.moveInDate}
              onChange={handleChange}
              errorText={fieldErrors.moveInDate}
            />
            {mode === 'create' && (
              <>
                <FormInput label="Ghi chú" labelColor={textColor} name="note" value={formData.note} onChange={handleChange} errorText={fieldErrors.note} />
                <FormSelect label="Loại chủ hộ" labelColor={textColor} name="headMode" value={formData.headMode} onChange={handleChange}>
                  <option value="new">Người mới</option>
                  <option value="existing">Nhân khẩu đã có</option>
                </FormSelect>
                <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">Chủ hộ</Text>
                {formData.headMode === 'existing' ? (
                  <>
                    <FormInput label="Mã nhân khẩu chủ hộ" labelColor={textColor} showRequired type="number" name="headExistingResidentId" value={formData.headExistingResidentId} onChange={handleChange} errorText={fieldErrors.headExistingResidentId} />
                    <FormSelect label="Loại cư trú của chủ hộ (nếu kích hoạt lại)" labelColor={textColor} name="headExistingResidenceType" value={formData.headExistingResidenceType} onChange={handleChange} errorText={fieldErrors.headExistingResidenceType}>
                      <option value="">Không gửi (giữ nguyên)</option>
                      {RESIDENCE_TYPE_VALUES.map((v) => (
                        <option key={v} value={v}>{formatEnumLabel(v)}</option>
                      ))}
                    </FormSelect>
                    {formData.headExistingResidenceType === 'TEMPORARY' && tempFields('head')}
                    <FormInput label="Mã chủ hộ mới của hộ cũ (tùy chọn)" labelColor={textColor} type="number" name="newHeadResidentId" value={formData.newHeadResidentId} onChange={handleChange} errorText={fieldErrors.newHeadResidentId} />
                    {formData.newHeadRelations.map((row, idx) => (
                      <Flex key={idx} gap="8px" align="end">
                        <FormInput label={`Mã nhân khẩu ${idx + 1}`} type="number" value={row.residentId} onChange={(e) => setRelationRow(idx, 'residentId', e.target.value)} errorText={fieldErrors[`newHeadRelations[${idx}].residentId`]} />
                        <FormSelect label={`Quan hệ ${idx + 1}`} value={row.relationToHead} onChange={(e) => setRelationRow(idx, 'relationToHead', e.target.value)} errorText={fieldErrors[`newHeadRelations[${idx}].relationToHead`]}>
                          <option value="">Chọn quan hệ</option>
                          {NON_HEAD_RELATION_VALUES.map((v) => (
                            <option key={v} value={v}>{formatEnumLabel(v)}</option>
                          ))}
                        </FormSelect>
                        <Button size="sm" type="button" onClick={() => setFormData((p) => ({ ...p, newHeadRelations: p.newHeadRelations.filter((_, i) => i !== idx) }))}>Xóa</Button>
                      </Flex>
                    ))}
                    {Object.entries(fieldErrors)
                      .filter(([key]) => key === 'newHeadRelations' || /^newHeadRelation\d+$/.test(key))
                      .map(([key, message]) => (
                        <Text key={key} color="red.500" fontSize="sm">{message}</Text>
                      ))}
                    <Button size="sm" type="button" onClick={() => setFormData((p) => ({ ...p, newHeadRelations: [...p.newHeadRelations, { residentId: '', relationToHead: '' }] }))}>
                      Thêm quan hệ chủ hộ mới
                    </Button>
                  </>
                ) : (
                  <>
                    <FormInput label="Họ và tên chủ hộ" labelColor={textColor} showRequired name="headFullName" value={formData.headFullName} onChange={handleChange} errorText={fieldErrors.headFullName} />
                    <FormInput label="Ngày sinh của chủ hộ" labelColor={textColor} showRequired type="date" name="headDateOfBirth" value={formData.headDateOfBirth} onChange={handleChange} errorText={fieldErrors.headDateOfBirth} />
                    <FormSelect label="Giới tính của chủ hộ" labelColor={textColor} showRequired name="headGender" value={formData.headGender} onChange={handleChange} errorText={fieldErrors.headGender}>
                      <option value="">Chọn giới tính</option>
                      {GENDER_VALUES.map((v) => (
                        <option key={v} value={v}>{formatEnumLabel(v)}</option>
                      ))}
                    </FormSelect>
                    <FormInput label="Số CCCD/Định danh của chủ hộ" labelColor={textColor} name="headIdNumber" value={formData.headIdNumber} onChange={handleChange} errorText={fieldErrors.headIdNumber} />
                    <FormSelect label="Loại cư trú của chủ hộ" labelColor={textColor} showRequired name="headResidenceType" value={formData.headResidenceType} onChange={handleChange} errorText={fieldErrors.headResidenceType}>
                      {RESIDENCE_TYPE_VALUES.map((v) => (
                        <option key={v} value={v}>{formatEnumLabel(v)}</option>
                      ))}
                    </FormSelect>
                    {showTemp && tempFields('head')}
                  </>
                )}
              </>
            )}
          </>
        )}
      </Flex>
    </BaseModal>
  );
};

export function MoveOutHouseholdModal({ isOpen, onClose, householdData, onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [moveOutDate, setMoveOutDate] = React.useState('');
  const [note, setNote] = React.useState('');
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setMoveOutDate('');
    setNote('');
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
      const result = await onSubmit({ moveOutDate, note: note.trim() || undefined });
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
        <FormInput label="Ghi chú" labelColor={textColor} name="note" value={note} onChange={(e) => setNote(e.target.value)} errorText={fieldErrors.note} />
      </Flex>
    </ConfirmModal>
  );
}

export default HouseholdModal;
