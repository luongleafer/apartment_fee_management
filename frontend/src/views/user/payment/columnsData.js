export {
  columnsDataDevelopment,
  columnsDataCheck,
  columnsDataColumns,
  columnsDataComplex,
} from 'variables/columnsData';

export const columnsComplaints = [
  {
    Header: "ID",
    accessor: "id",
  },
  {
    Header: "Tiêu đề",
    accessor: "title",
  },
  {
    Header: "Nội dung",
    accessor: "content",
  },
  {
    Header: "Ngày tạo",
    accessor: "createdAt",
  },
  {
    Header: "Loại",
    accessor: "type",
  },
  {
    Header: "Trạng thái",
    accessor: "status",
  },
];

export const columnsAppartmentDataColumns = [
  {
    Header: "ID",
    accessor: "id",
  },
  {
    Header: "Số căn hộ",
    accessor: "apartmentNumber",
  },
  {
    Header: "Số phòng",
    accessor: "roomNumber",
  },
  {
    Header: "Ngày tạo",
    accessor: "dateCreated",
  },
  {
    Header: "Diện tích (m²)",
    accessor: "area",
  },
  {
    Header: "Tầng",
    accessor: "floor",
  },
];

export const columnsBillDataColumns = [
  {
    Header: "ID",
    accessor: "id",
  },
  {
    Header: "Loại hóa đơn",
    accessor: "billType",
  },
  {
    Header: "Số tiền (VND)",
    accessor: "amount",
  },
  {
    Header: "Hạn nộp",
    accessor: "dueDate",
  },
  {
    Header: "Mô tả",
    accessor: "description",
  },
  {
    Header: "Trạng thái",
    accessor: "status",
  },
  {
    Header: "Ngày tạo",
    accessor: "createdAt",
  },
];
