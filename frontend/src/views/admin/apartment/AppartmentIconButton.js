import { MdEdit, MdVisibility } from 'react-icons/md';
import { Icon, IconButton, Flex, Text } from '@chakra-ui/react';
import { createColumnHelper } from '@tanstack/react-table';

const columnHelper = createColumnHelper();

const ActionsCell = ({ row, handleEdit, handleView }) => {
  return (
    <Flex>
      <IconButton
        aria-label="View Residents"
        icon={<Icon as={MdVisibility} w="24px" h="24px" color="black.600" />}
        size="sm"
        variant="ghost"
        onClick={() => handleView(row.id)}
      />
      <IconButton
        aria-label="Edit Apartment"
        icon={<Icon as={MdEdit} w="24px" h="24px" color="blue.500" />}
        size="sm"
        variant="ghost"
        onClick={() => handleEdit(row.id)}
      />
    </Flex>
  );
};

const columnsDataIcon = ({ handleEdit, handleView }) => {
  return [
    columnHelper.display({
      id: 'actions',
      header: () => (
        <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
          Options
        </Text>
      ),
      cell: (info) => (
        <ActionsCell
          row={info.row.original}
          handleEdit={handleEdit}
          handleView={handleView}
        />
      ),
    }),
  ];
};

export default columnsDataIcon;
