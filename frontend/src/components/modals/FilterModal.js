import {
  Flex,
  FormControl,
  FormLabel,
  Box,
  HStack,
  RadioGroup,
  Radio,
  Text,
  Spinner,
  useToast,
  useColorModeValue,
} from '@chakra-ui/react';
import * as React from 'react';
import { MdCheckCircle } from 'react-icons/md';
import api from 'services/apiConfig';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from './BaseModal';
import FormErrors from 'components/errors/FormErrors';

const DEFAULT_FILTER_LOGIC = 'AND';

const buildInitialFilters = (fields) =>
  fields.reduce(
    (acc, field) => ({
      ...acc,
      [field.name]: field.defaultValue ?? '',
    }),
    { filterLogic: DEFAULT_FILTER_LOGIC },
  );

/**
 * Config-driven filter modal shared by the user / apartment / bill tables.
 *
 * Field config:
 *   { name, label, column: 0|1, type?, placeholder?, options?, defaultValue? }
 *
 * `options` (when supplied) renders a FormSelect instead of a FormInput.
 * `pipeFields` are comma-joined values that must be sent pipe-separated.
 * `valueMap` optionally maps a raw field value to the value sent to the API.
 */
export default function FilterModal({
  isOpen,
  onClose,
  onFilterSuccess,
  title,
  endpoint,
  fields,
  filterLogicColumn = 0,
  errorColumn = 1,
  pipeFields = [],
  valueMap = {},
  noResultsTitle = 'No results',
  noResultsDescription = 'No records match the provided filters.',
  logLabel = 'Error fetching filtered data:',
}) {
  const toast = useToast();
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');
  const [filters, setFilters] = React.useState(() => buildInitialFilters(fields));
  const [isFiltering, setIsFiltering] = React.useState(false);
  const [filterSuccess, setFilterSuccess] = React.useState(false);
  const [error, setError] = React.useState([]);

  const fetchFilteredData = async () => {
    setIsFiltering(true);
    setFilterSuccess(false);
    setError([]);
    try {
      const filterParams = Object.entries(filters).reduce((acc, [key, value]) => {
        if (value === '' || value === null || value === 'None') {
          return acc;
        }

        if (pipeFields.includes(key)) {
          acc[key] = value.replace(/,/g, '|');
        } else if (valueMap[key]) {
          acc[key] = valueMap[key](value);
        } else {
          acc[key] = value;
        }
        return acc;
      }, {});

      const response = await api.get(endpoint, { params: filterParams });

      const newData = response.data.data || response.data;
      if (newData.length === 0) {
        toast({
          title: noResultsTitle,
          description: noResultsDescription,
          status: 'info',
          duration: 5000,
          isClosable: true,
        });
      }

      setFilterSuccess(true);
      setTimeout(() => {
        setIsFiltering(false);
        setFilterSuccess(false);
        onFilterSuccess(newData);
        onClose();
      }, 1000);
    } catch (err) {
      console.error(logLabel, err);
      setError([err.message || 'An error occurred while applying filters.']);
      setIsFiltering(false);
    }
  };

  const handleFilterChange = (e) => {
    const { name, value } = e.target;
    setFilters((prev) => ({ ...prev, [name]: value }));
  };

  const handleFilterLogicChange = (value) => {
    setFilters((prev) => ({ ...prev, filterLogic: value }));
  };

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    fetchFilteredData();
  };

  const handleResetFilters = () => {
    setFilters(buildInitialFilters(fields));
    setError([]);
  };

  const renderField = (field) => {
    if (field.options) {
      return (
        <FormSelect
          key={field.name}
          label={field.label}
          labelColor={textColor}
          showRequired
          name={field.name}
          value={filters[field.name]}
          onChange={handleFilterChange}
          placeholder={field.placeholder}
        >
          {field.options.map((option) => {
            const value = typeof option === 'string' ? option : option.value;
            const label = typeof option === 'string' ? option : option.label;
            return (
              <option key={value} value={value}>
                {label}
              </option>
            );
          })}
        </FormSelect>
      );
    }

    return (
      <FormInput
        key={field.name}
        label={field.label}
        labelColor={textColor}
        showRequired
        name={field.name}
        type={field.type}
        value={filters[field.name]}
        onChange={handleFilterChange}
        placeholder={field.placeholder}
      />
    );
  };

  const filterLogicGroup = (
    <FormControl>
      <FormLabel
        display="flex"
        ms="4px"
        fontSize="sm"
        fontWeight="500"
        color={textColor}
        mb="8px"
      >
        Filter Logic<Text color={brandStars}>*</Text>
      </FormLabel>
      <RadioGroup
        name="filterLogic"
        value={filters.filterLogic}
        onChange={handleFilterLogicChange}
      >
        <HStack spacing="24px">
          <Radio value="AND" fontSize="sm">
            And
          </Radio>
          <Radio value="OR" fontSize="sm">
            Or
          </Radio>
        </HStack>
      </RadioGroup>
    </FormControl>
  );

  const renderColumn = (column) => (
    <Box flex="1">
      {fields.filter((field) => (field.column ?? 0) === column).map(renderField)}
      {filterLogicColumn === column && filterLogicGroup}
      {errorColumn === column && <FormErrors errors={error} />}
    </Box>
  );

  return (
    <BaseModal
      isOpen={isOpen}
      onClose={onClose}
      title={title}
      footer={
        <>
          <ActionButton variant="whiteBrand" mr={3} onClick={handleResetFilters}>
            Reset
          </ActionButton>
          <ActionButton
            onClick={handleFilterSubmit}
            isDisabled={isFiltering}
            leftIcon={
              isFiltering ? (
                <Spinner size="sm" />
              ) : filterSuccess ? (
                <MdCheckCircle />
              ) : null
            }
          >
            {isFiltering ? 'Filtering...' : filterSuccess ? 'Success' : 'Filter'}
          </ActionButton>
        </>
      }
    >
      <form onSubmit={handleFilterSubmit}>
        <Flex direction="row" w="100%" gap="20px">
          {renderColumn(0)}
          {renderColumn(1)}
        </Flex>
      </form>
    </BaseModal>
  );
}
