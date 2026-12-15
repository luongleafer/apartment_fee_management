export const feeTypeColumns = [
  { Header: 'Tên', accessor: 'name' },
  { Header: 'Cách tính', accessor: 'calcMethod' },
  { Header: 'Đơn giá', accessor: 'unitPrice' },
  { Header: 'Trạng thái', accessor: 'isActive' },
];

export const periodColumns = [
  { Header: 'Tên', accessor: 'name' },
  { Header: 'Loại', accessor: 'type' },
  { Header: 'Ngày bắt đầu', accessor: 'startDate' },
  { Header: 'Ngày kết thúc', accessor: 'endDate' },
  { Header: 'Hạn nộp', accessor: 'paymentDueDate' },
  { Header: 'Trạng thái', accessor: 'status' },
];
