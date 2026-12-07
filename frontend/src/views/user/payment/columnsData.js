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
    Header: "TITLE",
    accessor: "title",
  },
  {
    Header: "CONTENT",
    accessor: "content",
  },
  {
    Header: "DATE CREATED",
    accessor: "createdAt",
  },
  {
    Header: "TYPE",
    accessor: "type",
  },
  {
    Header: "STATUS",
    accessor: "status",
  },
];

export const columnsAppartmentDataColumns = [
  {
    Header: "ID",
    accessor: "id",
  },
  {
    Header: "APARTMENT NUMBER",
    accessor: "apartmentNumber",
  },
  {
    Header: "ROOM NUMBER",
    accessor: "roomNumber",
  },
  {
    Header: "DATE CREATED",
    accessor: "dateCreated",
  },
  {
    Header: "AREA (m²)",
    accessor: "area",
  },
  {
    Header: "FLOOR",
    accessor: "floor",
  },
];

export const columnsBillDataColumns = [
  {
    Header: "ID",
    accessor: "id",
  },
  {
    Header: "BILL TYPE",
    accessor: "billType",
  },
  {
    Header: "Amount (VND)",
    accessor: "amount",
  },
  {
    Header: "DUE DATE",
    accessor: "dueDate",
  },
  {
    Header: "DESCRIPTION",
    accessor: "description",
  },
  {
    Header: "STATUS",
    accessor: "status",
  },
  {
    Header: "CREATED AT",
    accessor: "createdAt",
  },
];
