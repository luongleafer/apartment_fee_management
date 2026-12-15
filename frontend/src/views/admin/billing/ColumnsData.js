// Column configs for the ServerTable-backed billing lists. Headers/accessors
// keep the HEAD table order; cell formatting lives in each list's formatCell.
export const obligationColumns = [
  { Header: 'Mã căn hộ', accessor: 'apartmentCode' },
  { Header: 'Loại phí', accessor: 'feeTypeName' },
  { Header: 'Số lượng', accessor: 'quantity' },
  { Header: 'Đơn giá', accessor: 'unitPrice' },
  { Header: 'Số tiền phải nộp', accessor: 'amountDue' },
  { Header: 'Đã nộp', accessor: 'amountPaid' },
  { Header: 'Trạng thái', accessor: 'status' },
];

export const paymentColumns = [
  { Header: 'Mã thanh toán', accessor: 'paymentId' },
  { Header: 'Căn hộ', accessor: 'apartmentCode' },
  { Header: 'Loại phí', accessor: 'feeTypeName' },
  { Header: 'Số tiền', accessor: 'amount' },
  { Header: 'Phương thức', accessor: 'method' },
  { Header: 'Thời gian nộp', accessor: 'paidAt' },
  { Header: 'Trạng thái', accessor: 'status' },
];
