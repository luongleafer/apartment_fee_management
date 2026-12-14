import { Box, Button, Flex, Text, useColorModeValue } from '@chakra-ui/react';
import * as React from 'react';
import ActionButton from 'components/buttons/ActionButton';
import FormErrors from 'components/errors/FormErrors';
import FormInput from 'components/fields/FormInput';
import FormDateInput from 'components/fields/FormDateInput';
import FormSelect from 'components/fields/FormSelect';
import BaseModal from 'components/modals/BaseModal';
import {
  formatDate,
  formatEnumLabel,
  RESIDENCE_CHANGE_LABELS,
  RESIDENT_LABELS,
} from 'utils/formatters';
import {
  GENDER_VALUES,
  NON_HEAD_RELATION_VALUES,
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
  createMode: 'new',
  changeType: 'BIRTH',
  changeDate: '',
  note: '',
  residentId: '',
  tempFromDate: '',
  tempToDate: '',
  tempReason: '',
};

const has = (value) => value !== undefined && value !== null && String(value).trim() !== '';

// Map nested backend paths (AddResidentRequest + TemporaryResidenceInput)
// to ResidentModal form keys; a stray head.* prefix is stripped defensively.
export function mapResidentServerField(field, mode, createMode) {
  if (!field) return null;
  const direct = field.startsWith('head.') ? field.slice('head.'.length) : field;
  // Mode-aware: unrendered keys stay unmapped so the summary fallback fires.
  const allowed =
    mode === 'edit'
      ? ['fullName', 'dateOfBirth', 'gender', 'idNumber', 'relationToHead']
      : createMode === 'existing'
        ? ['residentId', 'relationToHead', 'residenceType', 'changeDate', 'note']
        : [
            'householdId', 'residentId', 'fullName', 'dateOfBirth', 'gender', 'idNumber',
            'relationToHead', 'residenceType', 'changeType', 'changeDate', 'note',
          ];
  if (allowed.includes(direct)) return direct;
  // temporaryResidence stays mapped in create modes (fields render when
  // TEMPORARY); in edit it is never sent/rendered -> summary fallback.
  if (mode === 'edit') return null;
  const tempMatch = direct.match(/^temporaryResidence\.(\w+)$/);
  if (tempMatch) {
    return { fromDate: 'tempFromDate', toDate: 'tempToDate', reason: 'tempReason' }[tempMatch[1]] || null;
  }
  return null;
}

// Map ResidenceChangeRequest paths: newHead.residentId -> newHeadResidentId,
// newHead.relations[i].* -> newHeadRelations[i].*, relations[i].* stays.
export function mapResidenceChangeServerField(field) {
  if (!field) return null;
  if (['type', 'changeDate', 'note', 'toHouseholdId', 'relationToHead'].includes(field)) return field;
  const newHeadRelation = field.match(/^newHead\.relations\[(\d+)\]\.(\w+)$/);
  if (newHeadRelation) return `newHeadRelations[${newHeadRelation[1]}].${newHeadRelation[2]}`;
  if (field === 'newHead.relations') return 'newHeadRelations';
  if (field === 'newHead.residentId') return 'newHeadResidentId';
  if (/^relations\[\d+\]\.\w+$/.test(field) || field === 'relations') return field;
  return null;
}

function applyMappedServerErrors(result, mapField) {
  const mapped = {};
  const unmappedMessages = [];
  Object.entries(result.fieldErrors || {}).forEach(([field, message]) => {
    const key = mapField(field);
    if (key) mapped[key] = message;
    else unmappedMessages.push(message);
  });
  return {
    fieldErrors: mapped,
    summary: result.message || (unmappedMessages.length ? unmappedMessages.join(' | ') : null),
  };
}

// Validation for POST /residents/{id}/changes (NEW types only).
export function validateResidenceChange(form = {}) {
  const errors = {};
  if (!form.type || !RESIDENCE_CHANGE_TYPES.includes(form.type)) {
    errors.type = 'Loại thay đổi không hợp lệ.';
  }
  if (!form.changeDate) errors.changeDate = 'Ngày thay đổi là bắt buộc.';
  if (form.type === 'TRANSFER') {
    if (!has(form.toHouseholdId)) errors.toHouseholdId = 'Hộ gia đình đích là bắt buộc khi chuyển hộ.';
    if (!has(form.relationToHead)) errors.relationToHead = 'Quan hệ với chủ hộ là bắt buộc.';
    else if (form.relationToHead === 'HEAD') errors.relationToHead = 'Đổi chủ hộ phải dùng thao tác đổi chủ hộ';
  }
  if (form.type === 'HEAD_CHANGE') {
    // Path id = NEW head (chosen here); relations cover every remaining
    // ACTIVE member EXCEPT the new head (old head included). Client checks
    // presence/non-HEAD/exclusion; the exact-set check stays server-side.
    if (!has(form.newHeadResidentId)) {
      errors.newHeadResidentId = 'Chủ hộ mới là bắt buộc.';
    }
    const rows = form.relations || [];
    if (!rows.length || rows.some((r) => !has(r.residentId) || !has(r.relationToHead) || r.relationToHead === 'HEAD'
      || (has(form.newHeadResidentId) && String(r.residentId) === String(form.newHeadResidentId)))) {
      errors.relations = 'Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ';
    }
  }
  if (['DEATH', 'MOVE_OUT', 'TRANSFER'].includes(form.type) && has(form.newHeadResidentId)) {
    const rows = form.newHeadRelations || [];
    if (rows.some((r) => !has(r.residentId) || !has(r.relationToHead) || r.relationToHead === 'HEAD')) {
      errors.newHeadRelations = 'Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ';
    }
  }
  return errors;
}

function changeFieldValue(row, accessor) {
  if (accessor === 'recordedBy') return row.recordedBy?.fullName || '';
  if (accessor === 'type') {
    return formatEnumLabel(row[accessor], RESIDENCE_CHANGE_LABELS) || row[accessor] || '';
  }
  if (accessor === 'relationToHead') {
    return formatEnumLabel(row[accessor], RESIDENT_LABELS) || row[accessor] || '';
  }
  if (accessor === 'changeDate') return formatDate(row[accessor]);
  return row[accessor] ?? '';
}

// Pragmatic relations editor: resident select (from household members when
// available, numeric input otherwise) + non-HEAD relation select per row.
export function RelationsEditor({ label, members = [], rows = [], onChange, textColor, rowErrors = {} }) {
  const setRow = (idx, key, value) =>
    onChange(rows.map((r, i) => (i === idx ? { ...r, [key]: value } : r)));
  return (
    <Box>
      <Text fontSize="sm" fontWeight="700" mt="8px" mb="4px">{label}</Text>
      {rows.map((row, idx) => (
        <Flex key={idx} gap="8px" align="end" mb="8px">
          {members.length > 0 ? (
            <FormSelect
              label={`Nhân khẩu ${idx + 1}`}
              labelColor={textColor}
              value={String(row.residentId || '')}
              onChange={(e) => setRow(idx, 'residentId', e.target.value)}
              errorText={rowErrors[`${idx}.residentId`]}
            >
              <option value="">Chọn nhân khẩu</option>
              {members.map((m) => (
                <option key={m.id} value={String(m.id)}>{m.fullName}</option>
              ))}
            </FormSelect>
          ) : (
            <FormInput
              label={`Mã nhân khẩu ${idx + 1}`}
              labelColor={textColor}
              type="number"
              value={row.residentId}
              onChange={(e) => setRow(idx, 'residentId', e.target.value)}
              errorText={rowErrors[`${idx}.residentId`]}
            />
          )}
          <FormSelect
            label={`Quan hệ ${idx + 1}`}
            labelColor={textColor}
            value={row.relationToHead}
            onChange={(e) => setRow(idx, 'relationToHead', e.target.value)}
            errorText={rowErrors[`${idx}.relationToHead`]}
          >
            <option value="">Chọn quan hệ</option>
            {NON_HEAD_RELATION_VALUES.map((value) => (
              <option key={value} value={value}>{formatEnumLabel(value)}</option>
            ))}
          </FormSelect>
          <Button size="sm" type="button" onClick={() => onChange(rows.filter((_, i) => i !== idx))}>Xóa</Button>
        </Flex>
      ))}
      <Button
        size="sm" type="button"
        onClick={() => onChange([...rows, { residentId: '', relationToHead: '' }])}
      >
        Thêm quan hệ
      </Button>
    </Box>
  );
}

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
      setFormData({ ...emptyResident, householdId: householdOptions[0]?.id ?? '' });
    } else {
      setFormData({
        ...emptyResident,
        householdId: residentData?.householdId ?? '',
        fullName: residentData?.fullName || '',
        dateOfBirth: residentData?.dateOfBirth || '',
        gender: residentData?.gender || '',
        idNumber: residentData?.idNumber || '',
        relationToHead: residentData?.relationToHead || 'CHILD',
        residenceType: residentData?.residenceType || 'PERMANENT',
      });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, mode, residentData]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const validate = () => {
    const errors = {};
    if (mode === 'create') {
      if (!String(formData.householdId).trim()) errors.householdId = 'Hộ gia đình là bắt buộc.';
      if (formData.createMode === 'existing') {
        if (!String(formData.residentId).trim()) errors.residentId = 'Mã nhân khẩu là bắt buộc khi kích hoạt lại.';
        if (!formData.changeDate) errors.changeDate = 'Ngày chuyển đến là bắt buộc.';
      } else {
        if (!formData.fullName.trim()) errors.fullName = 'Họ và tên là bắt buộc.';
        if (!formData.dateOfBirth) errors.dateOfBirth = 'Ngày sinh là bắt buộc.';
        if (!formData.gender) errors.gender = 'Giới tính là bắt buộc.';
        if (formData.changeType === 'MOVE_IN' && !formData.changeDate) {
          errors.changeDate = 'Ngày chuyển đến là bắt buộc.';
        }
      }
      if (!formData.relationToHead) errors.relationToHead = 'Quan hệ là bắt buộc.';
      else if (formData.relationToHead === 'HEAD') {
        errors.relationToHead = 'Đổi chủ hộ phải dùng thao tác đổi chủ hộ';
      }
      if (!formData.residenceType) errors.residenceType = 'Loại cư trú là bắt buộc.';
      if (formData.residenceType === 'TEMPORARY' && !formData.tempToDate) {
        errors.tempToDate = 'Ngày kết thúc tạm trú là bắt buộc.';
      }
    } else if (mode === 'edit') {
      if (!formData.fullName.trim()) errors.fullName = 'Họ và tên là bắt buộc.';
      if (!formData.dateOfBirth) errors.dateOfBirth = 'Ngày sinh là bắt buộc.';
      if (!formData.gender) errors.gender = 'Giới tính là bắt buộc.';
      if (!formData.relationToHead) errors.relationToHead = 'Quan hệ là bắt buộc.';
      const orig = residentData?.relationToHead;
      if ((orig === 'HEAD' && formData.relationToHead !== 'HEAD') ||
          (orig && orig !== 'HEAD' && formData.relationToHead === 'HEAD')) {
        errors.relationToHead = 'Đổi chủ hộ phải dùng thao tác đổi chủ hộ';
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
      if (isFormError(result)) {
        const applied = applyMappedServerErrors(result, (field) =>
          mapResidentServerField(field, mode, formData.createMode));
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
      ? 'Tạo nhân khẩu'
      : mode === 'edit'
        ? 'Sửa nhân khẩu'
        : 'Chi tiết nhân khẩu';
  const readOnly = mode === 'view';
  const changeRows = Array.isArray(changes) ? changes : changes?.content || [];
  const isCreate = mode === 'create';
  const isExisting = isCreate && formData.createMode === 'existing';
  const showTemp = formData.residenceType === 'TEMPORARY';
  const tempFields = (
    <>
      <FormDateInput label="Ngày bắt đầu tạm trú" labelColor={textColor} name="tempFromDate" value={formData.tempFromDate} onChange={handleChange} errorText={fieldErrors.tempFromDate} />
      <FormDateInput label="Ngày kết thúc tạm trú" labelColor={textColor} showRequired name="tempToDate" value={formData.tempToDate} onChange={handleChange} errorText={fieldErrors.tempToDate} />
      <FormInput label="Lý do tạm trú" labelColor={textColor} name="tempReason" value={formData.tempReason} onChange={handleChange} errorText={fieldErrors.tempReason} />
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
        {isCreate && (
          <>
            {householdOptions.length > 0 ? (
              <FormSelect label="Hộ gia đình" labelColor={textColor} showRequired name="householdId" value={String(formData.householdId)} onChange={handleChange} errorText={fieldErrors.householdId}>
                {householdOptions.map((household) => (
                  <option key={household.id} value={String(household.id)}>
                    Hộ gia đình {household.id}
                    {household.apartmentCode ? ` (Căn hộ ${household.apartmentCode})` : household.apartmentId ? ` (Căn hộ ${household.apartmentId})` : ''}
                  </option>
                ))}
              </FormSelect>
            ) : (
              <FormInput label="Mã hộ gia đình" labelColor={textColor} showRequired type="number" name="householdId" value={formData.householdId} onChange={handleChange} errorText={fieldErrors.householdId} />
            )}
            <FormSelect label="Loại nhân khẩu" labelColor={textColor} name="createMode" value={formData.createMode} onChange={handleChange}>
              <option value="new">Người mới</option>
              <option value="existing">Kích hoạt lại nhân khẩu đã chuyển đi</option>
            </FormSelect>
          </>
        )}
        {isExisting ? (
          <>
            <FormInput label="Mã nhân khẩu" labelColor={textColor} showRequired type="number" name="residentId" value={formData.residentId} onChange={handleChange} errorText={fieldErrors.residentId} />
            <FormDateInput label="Ngày chuyển đến" labelColor={textColor} showRequired name="changeDate" value={formData.changeDate} onChange={handleChange} errorText={fieldErrors.changeDate} />
            <FormInput label="Ghi chú" labelColor={textColor} name="note" value={formData.note} onChange={handleChange} errorText={fieldErrors.note} />
          </>
        ) : (
          <>
            <FormInput label="Họ và tên" labelColor={textColor} showRequired={!readOnly} name="fullName" value={formData.fullName} onChange={handleChange} isReadOnly={readOnly} errorText={fieldErrors.fullName} />
            <FormDateInput label="Ngày sinh" labelColor={textColor} showRequired={!readOnly} name="dateOfBirth" value={formData.dateOfBirth} onChange={handleChange} isReadOnly={readOnly} errorText={fieldErrors.dateOfBirth} />
            {readOnly ? (
              <FormInput label="Giới tính" labelColor={textColor} name="gender" value={formatEnumLabel(formData.gender)} isReadOnly />
            ) : (
              <FormSelect label="Giới tính" labelColor={textColor} showRequired name="gender" value={formData.gender} onChange={handleChange} errorText={fieldErrors.gender}>
                <option value="">Chọn giới tính</option>
                {GENDER_VALUES.map((value) => (
                  <option key={value} value={value}>{formatEnumLabel(value)}</option>
                ))}
              </FormSelect>
            )}
            <FormInput label="Số CCCD/Định danh" labelColor={textColor} name="idNumber" value={formData.idNumber} onChange={handleChange} isReadOnly={readOnly} errorText={fieldErrors.idNumber} />
            {isCreate && (
              <>
                <FormSelect label="Loại chuyển đến" labelColor={textColor} name="changeType" value={formData.changeType} onChange={handleChange} errorText={fieldErrors.changeType}>
                  <option value="BIRTH">Sinh</option>
                  <option value="MOVE_IN">Chuyển đến</option>
                </FormSelect>
                {formData.changeType === 'MOVE_IN' && (
                  <FormDateInput label="Ngày chuyển đến" labelColor={textColor} showRequired name="changeDate" value={formData.changeDate} onChange={handleChange} errorText={fieldErrors.changeDate} />
                )}
                <FormInput label="Ghi chú" labelColor={textColor} name="note" value={formData.note} onChange={handleChange} errorText={fieldErrors.note} />
              </>
            )}
          </>
        )}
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
          {(isCreate ? NON_HEAD_RELATION_VALUES : RELATION_VALUES).map((value) => (
            <option key={value} value={value}>
              {formatEnumLabel(value)}
            </option>
          ))}
        </FormSelect>
        {isCreate ? (
          <>
            <FormSelect label="Loại cư trú" labelColor={textColor} showRequired name="residenceType" value={formData.residenceType} onChange={handleChange} errorText={fieldErrors.residenceType}>
              {RESIDENCE_TYPE_VALUES.map((value) => (
                <option key={value} value={value}>{formatEnumLabel(value)}</option>
              ))}
            </FormSelect>
            {showTemp && tempFields}
          </>
        ) : (
          readOnly && (
            <Box>
              <Text fontSize="sm">Mã hộ gia đình: {residentData?.householdId ?? ''}</Text>
              <Text fontSize="sm">Mã căn hộ: {residentData?.apartmentCode ?? ''}</Text>
              <Text fontSize="sm">Loại cư trú: {formatEnumLabel(residentData?.residenceType)}</Text>
            </Box>
          )
        )}
        {readOnly && (
          <Box>
            <Text fontSize="sm">Trạng thái: {formatEnumLabel(residentData?.status, RESIDENT_LABELS)}</Text>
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
  type: 'MOVE_OUT',
  toHouseholdId: '',
  relationToHead: '',
  changeDate: '',
  note: '',
  newHeadResidentId: '',
  newHeadRelations: [],
  relations: [],
};

export function ResidenceChangeModal({ isOpen, onClose, residentData, householdOptions = [], members = [], onSubmit }) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = React.useState(emptyChange);
  const [fieldErrors, setFieldErrors] = React.useState({});
  const [summary, setSummary] = React.useState(null);
  const [isSubmitting, setIsSubmitting] = React.useState(false);

  React.useEffect(() => {
    if (!isOpen) return;
    setFormData(emptyChange);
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
        const applied = applyMappedServerErrors(result, mapResidenceChangeServerField);
        setFieldErrors(applied.fieldErrors);
        setSummary(applied.summary);
      } else {
        onClose();
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const type = formData.type;
  const rowErrorsFor = (prefix) =>
    Object.fromEntries(
      Object.entries(fieldErrors)
        .map(([key, message]) => {
          const match = key.match(new RegExp(`^${prefix}\\[(\\d+)\\]\\.(\\w+)$`));
          return match ? [`${match[1]}.${match[2]}`, message] : null;
        })
        .filter(Boolean),
    );
  const showNewHead = ['DEATH', 'MOVE_OUT', 'TRANSFER'].includes(type);
  const memberOptions = members.length > 0 ? members : [];
  // HEAD_CHANGE candidates: ACTIVE members who are not the current head.
  const newHeadCandidates = memberOptions.filter((m) => m.relationToHead !== 'HEAD');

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
        <FormSelect label="Loại thay đổi" labelColor={textColor} showRequired name="type" value={formData.type} onChange={handleChange} errorText={fieldErrors.type}>
          {RESIDENCE_CHANGE_TYPES.map((value) => (
            <option key={value} value={value}>
              {formatEnumLabel(value, RESIDENCE_CHANGE_LABELS)}
            </option>
          ))}
        </FormSelect>
        {type === 'TRANSFER' && (
          <>
            <FormInput label="Mã hộ gia đình đích" labelColor={textColor} showRequired type="number" name="toHouseholdId" value={formData.toHouseholdId} onChange={handleChange} errorText={fieldErrors.toHouseholdId} />
            <FormSelect label="Quan hệ với chủ hộ" labelColor={textColor} showRequired name="relationToHead" value={formData.relationToHead} onChange={handleChange} errorText={fieldErrors.relationToHead}>
              <option value="">Chọn quan hệ</option>
              {NON_HEAD_RELATION_VALUES.map((value) => (
                <option key={value} value={value}>{formatEnumLabel(value)}</option>
              ))}
            </FormSelect>
          </>
        )}
        <FormDateInput label="Ngày thay đổi" labelColor={textColor} showRequired name="changeDate" value={formData.changeDate} onChange={handleChange} errorText={fieldErrors.changeDate} />
        <FormInput label="Ghi chú" labelColor={textColor} name="note" value={formData.note} onChange={handleChange} errorText={fieldErrors.note} />
        {showNewHead && (
          <>
            <FormInput label="Mã chủ hộ mới (khi chủ hộ rời hộ)" labelColor={textColor} type="number" name="newHeadResidentId" value={formData.newHeadResidentId} onChange={handleChange} errorText={fieldErrors.newHeadResidentId} />
            <RelationsEditor
              label="Quan hệ của các nhân khẩu còn lại với chủ hộ mới"
              members={memberOptions}
              rows={formData.newHeadRelations}
              onChange={(rows) => setFormData((p) => ({ ...p, newHeadRelations: rows }))}
              textColor={textColor}
              rowErrors={rowErrorsFor('newHeadRelations')}
            />
            {fieldErrors.newHeadRelations && <Text color="red.500" fontSize="sm">{fieldErrors.newHeadRelations}</Text>}
          </>
        )}
        {type === 'HEAD_CHANGE' && (
          <>
            {newHeadCandidates.length > 0 ? (
              <FormSelect label="Chủ hộ mới" labelColor={textColor} showRequired name="newHeadResidentId" value={String(formData.newHeadResidentId)} onChange={handleChange} errorText={fieldErrors.newHeadResidentId}>
                <option value="">Chọn chủ hộ mới</option>
                {newHeadCandidates.map((m) => (
                  <option key={m.id} value={String(m.id)}>{m.fullName}</option>
                ))}
              </FormSelect>
            ) : (
              <FormInput label="Mã chủ hộ mới" labelColor={textColor} showRequired type="number" name="newHeadResidentId" value={formData.newHeadResidentId} onChange={handleChange} errorText={fieldErrors.newHeadResidentId} />
            )}
            <RelationsEditor
              label="Quan hệ của mọi nhân khẩu còn lại (bắt buộc đủ, trừ chủ hộ mới)"
              members={memberOptions.filter((m) => String(m.id) !== String(formData.newHeadResidentId || ''))}
              rows={formData.relations}
              onChange={(rows) => setFormData((p) => ({ ...p, relations: rows }))}
              textColor={textColor}
              rowErrors={rowErrorsFor('relations')}
            />
            {fieldErrors.relations && <Text color="red.500" fontSize="sm">{fieldErrors.relations}</Text>}
          </>
        )}
      </Flex>
    </BaseModal>
  );
}

export default ResidentModal;
