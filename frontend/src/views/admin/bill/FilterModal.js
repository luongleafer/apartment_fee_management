import FilterModal from 'components/modals/FilterModal';

const fields = [
  {
    name: 'apartmentNumber',
    label: 'Số căn hộ',
    column: 0,
    placeholder: 'Nhập số căn hộ',
  },
  {
    name: 'description',
    label: 'Mô tả',
    column: 0,
    placeholder: 'Nhập mô tả',
  },
  {
    name: 'minAmount',
    label: 'Số tiền tối thiểu',
    column: 0,
    type: 'number',
    placeholder: 'Nhập số tiền tối thiểu',
  },
  {
    name: 'maxAmount',
    label: 'Số tiền tối đa',
    column: 0,
    type: 'number',
    placeholder: 'Nhập số tiền tối đa',
  },
  {
    name: 'billType',
    label: 'Loại hóa đơn',
    column: 0,
    placeholder: 'Chọn loại hóa đơn',
    options: [
      { value: 'FIXED_COST', label: 'Chi phí cố định' },
      { value: 'SERVICE_COST', label: 'Chi phí dịch vụ' },
      { value: 'CONTRIBUTION', label: 'Đóng góp' },
      { value: 'ELECTRICITY', label: 'Điện' },
      { value: 'WATER', label: 'Nước' },
      { value: 'OTHER', label: 'Khác' },
    ],
  },
  {
    name: 'fromDueDate',
    label: 'Hạn nộp từ',
    column: 1,
    type: 'date',
    placeholder: 'Chọn hạn nộp từ',
  },
  {
    name: 'toDueDate',
    label: 'Hạn nộp đến',
    column: 1,
    type: 'date',
    placeholder: 'Chọn hạn nộp đến',
  },
  {
    name: 'status',
    label: 'Trạng thái',
    column: 1,
    placeholder: 'Nhập trạng thái',
  },
  {
    name: 'floors',
    label: 'Tầng',
    column: 1,
    placeholder: 'Nhập tầng (ví dụ: 1,2,3)',
  },
];

export default function BillFilterModal(props) {
  return (
    <FilterModal
      {...props}
      title="Lọc hóa đơn"
      endpoint="/bills/filter"
      fields={fields}
      filterLogicColumn={1}
      pipeFields={['floors']}
      noResultsTitle="Không có hóa đơn khả dụng"
      noResultsDescription="Không có hóa đơn nào khớp với bộ lọc đã chọn."
      logLabel="Lỗi khi tải hóa đơn:"
    />
  );
}
