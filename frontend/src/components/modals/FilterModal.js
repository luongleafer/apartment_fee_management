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
  useColorModeValue,
} from '@chakra-ui/react';
import * as React from 'react';
import { MdCheckCircle } from 'react-icons/md';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
import ActionButton from 'components/buttons/ActionButton';
import BaseModal from './BaseModal';
import FormErrors from 'components/errors/FormErrors';

const DEFAULT_FILTER_LOGIC = 'AND';

const buildInitialFilters = (fields, initialValues = {}) =>
  fields.reduce(
    (acc, field) => ({
      ...acc,
      [field.name]: field.name in initialValues
        ? initialValues[field.name] ?? ''
        : field.defaultValue ?? '',
    }),
    {
      filterLogic: initialValues.filterLogic ?? DEFAULT_FILTER_LOGIC,
    },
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
  fields,
  filterLogicColumn = 0,
  errorColumn = 1,
  pipeFields = [],
  valueMap = {},
  initialValues = {},
}) {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');
  const [filters, setFilters] = React.useState(() =>
    buildInitialFilters(fields, initialValues),
  );

  // Reseed from the caller's currently-applied params each time the modal
  // opens, so a previously applied search/filter is not silently dropped.
  React.useEffect(() => {
    if (isOpen) {
      setFilters(buildInitialFilters(fields, initialValues));
      setError([]);
    }
    // fields/initialValues are config for this mount; only reseed on open.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen]);
  const [isFiltering, setIsFiltering] = React.useState(false);
  const [filterSuccess, setFilterSuccess] = React.useState(false);
  const [error, setError] = React.useState([]);

  // Modal chỉ tạo filter params và gửi lên parent; parent/Query chịu trách nhiệm gọi API.
  const applyFilters = () => {
    setError([]);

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

    setIsFiltering(true);
    setFilterSuccess(true);
    setTimeout(() => {
      setIsFiltering(false);
      setFilterSuccess(false);
      onFilterSuccess(filterParams);
      onClose();
    }, 300);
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
    applyFilters();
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
