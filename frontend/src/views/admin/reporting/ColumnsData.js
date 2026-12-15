export const obligationReportColumns = [
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Loại phí', accessor: 'feeTypeName' },
  { Header: 'Số lượng', accessor: 'quantity' },
  { Header: 'Đơn giá', accessor: 'unitPrice' },
  { Header: 'Số tiền phải nộp', accessor: 'amountDue' },
  { Header: 'Đã nộp', accessor: 'amountPaid' },
  { Header: 'Trạng thái', accessor: 'status' },
];

export const paymentReportColumns = [
  { Header: 'Mã thanh toán', accessor: 'paymentId' },
  { Header: 'Căn hộ', accessor: 'apartmentCode' },
  { Header: 'Loại phí', accessor: 'feeTypeName' },
  { Header: 'Số tiền', accessor: 'amount' },
  { Header: 'Phương thức', accessor: 'method' },
  { Header: 'Thời gian nộp', accessor: 'paidAt' },
  { Header: 'Trạng thái', accessor: 'status' },
];
