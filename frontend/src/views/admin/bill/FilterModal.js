import {
    Flex,
    FormControl,
    FormLabel,
    Modal,
    ModalOverlay,
    ModalContent,
    ModalHeader,
    ModalBody,
    ModalFooter,
    Button,
    RadioGroup,
    Radio,
    HStack,
    Spinner,
    useToast,
    useColorModeValue,
    Box,
    Text,
  } from '@chakra-ui/react';
  import * as React from 'react';
  import { MdCheckCircle } from 'react-icons/md';
  import { WarningIcon } from '@chakra-ui/icons';
  import axios from 'axios';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
  
  const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
  
  export default function BillFilterModal({ isOpen, onClose, onFilterSuccess }) {
    const toast = useToast();
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const brandStars = useColorModeValue('brand.500', 'brand.400');
    const [filters, setFilters] = React.useState({
      apartmentNumber: '',
      description: '',
      minAmount: '',
      maxAmount: '',
      billType: '',
      fromDueDate: '',
      toDueDate: '',
      status: '',
      floors: '',
      filterLogic: 'AND',
    });
    const [isFiltering, setIsFiltering] = React.useState(false);
    const [filterSuccess, setFilterSuccess] = React.useState(false);
    const [error, setError] = React.useState([]);
  
    const billTypeOptions = [
      'FIXED_COST',
      'SERVICE_COST',
      'CONTRIBUTION',
      'ELECTRICITY',
      'WATER',
      'OTHER',
    ];
  
    const fetchFilteredData = async () => {
      setIsFiltering(true);
      setFilterSuccess(false);
      setError([]);
      try {
        const token = localStorage.getItem('token');
        if (!token) {
          throw new Error('Token not found');
        }
  
        // Chuyển dấu phẩy thành dấu | cho floors
        const filterParams = Object.entries(filters).reduce((acc, [key, value]) => {
          if (value !== '' && value !== null) {
            if (key === 'floors') {
              acc[key] = value.replace(/,/g, '|');
            } else {
              acc[key] = value;
            }
          }
          return acc;
        }, {});
  
        const response = await axios.get(`${API_BASE_URL}/api/bills/filter`, {
          headers: {
            Authorization: `Bearer ${token}`,
          },
          params: filterParams,
        });
  
        const newData = response.data.data || response.data;
        if (newData.length === 0) {
          toast({
            title: 'No available bills',
            description: 'No bills match the provided filters.',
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
      } catch (error) {
        console.error('Error fetching bills:', error);
        const errorMessage = error.message || 'An error occurred while applying filters.';
        setError([errorMessage]);
        setIsFiltering(false);
      }
    };
  
    const handleFilterChange = (e) => {
      const { name, value } = e.target;
      setFilters((prev) => ({
        ...prev,
        [name]: value,
      }));
    };
  
    const handleFilterLogicChange = (value) => {
      setFilters((prev) => ({
        ...prev,
        filterLogic: value,
      }));
    };
  
    const handleFilterSubmit = (e) => {
      e.preventDefault();
      fetchFilteredData();
    };
  
    const handleResetFilters = () => {
      setFilters({
        apartmentNumber: '',
        description: '',
        minAmount: '',
        maxAmount: '',
        billType: '',
        fromDueDate: '',
        toDueDate: '',
        status: '',
        floors: '',
        filterLogic: 'AND',
      });
      setError([]);
    };
  
    return (
      <Modal isOpen={isOpen} onClose={onClose} size="5xl">
        <ModalOverlay />
        <ModalContent>
          <ModalHeader>Filter Bills</ModalHeader>
          <ModalBody>
            <form onSubmit={handleFilterSubmit}>
              <Flex direction="row" w="100%" gap="20px">
                <Box flex="1">
                  <FormControl>
                    <FormInput
                      label="Apartment Number"
                      labelColor={textColor}
                      showRequired
                      name="apartmentNumber"
                      value={filters.apartmentNumber}
                      onChange={handleFilterChange}
                      placeholder="Enter apartment number"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="Description"
                      labelColor={textColor}
                      showRequired
                      name="description"
                      value={filters.description}
                      onChange={handleFilterChange}
                      placeholder="Enter description"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="Min Amount"
                      labelColor={textColor}
                      showRequired
                      name="minAmount"
                      type="number"
                      value={filters.minAmount}
                      onChange={handleFilterChange}
                      placeholder="Enter min amount"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="Max Amount"
                      labelColor={textColor}
                      showRequired
                      name="maxAmount"
                      type="number"
                      value={filters.maxAmount}
                      onChange={handleFilterChange}
                      placeholder="Enter max amount"
                    />
                  </FormControl>
                  <FormControl>
                    <FormSelect
                      label="Bill Type"
                      labelColor={textColor}
                      showRequired
                      name="billType"
                      value={filters.billType}
                      onChange={handleFilterChange}
                      placeholder="Select bill type"
                    >
                      {billTypeOptions.map((type) => (
                        <option key={type} value={type}>
                          {type}
                        </option>
                      ))}
                    </FormSelect>
                  </FormControl>
                </Box>
                <Box flex="1">
                  <FormControl>
                    <FormInput
                      label="From Due Date"
                      labelColor={textColor}
                      showRequired
                      name="fromDueDate"
                      type="date"
                      value={filters.fromDueDate}
                      onChange={handleFilterChange}
                      placeholder="Select from due date"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="To Due Date"
                      labelColor={textColor}
                      showRequired
                      name="toDueDate"
                      type="date"
                      value={filters.toDueDate}
                      onChange={handleFilterChange}
                      placeholder="Select to due date"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="Status"
                      labelColor={textColor}
                      showRequired
                      name="status"
                      value={filters.status}
                      onChange={handleFilterChange}
                      placeholder="Enter status"
                    />
                  </FormControl>
                  <FormControl>
                    <FormInput
                      label="Floors"
                      labelColor={textColor}
                      showRequired
                      name="floors"
                      value={filters.floors}
                      onChange={handleFilterChange}
                      placeholder="Enter floors (e.g., 1,2,3)"
                    />
                  </FormControl>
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
                  {error.length > 0 && (
                    <Box ms="4px" mb="8px">
                      {error.map((errMsg, index) => (
                        <Text
                          key={index}
                          fontSize="sm"
                          fontWeight="bold"
                          color="red.500"
                          display="flex"
                          alignItems="center"
                        >
                          <WarningIcon boxSize={4} color="red.500" mr={2} />
                          {errMsg}
                        </Text>
                      ))}
                    </Box>
                  )}
                </Box>
              </Flex>
            </form>
          </ModalBody>
          <ModalFooter>
            <Button
              variant="whiteBrand"
              color="dark"
              fontSize="sm"
              fontWeight="500"
              borderRadius="10px"
              px="15px"
              py="5px"
              mr={3}
              onClick={handleResetFilters}
            >
              Reset
            </Button>
            <Button
              variant="darkBrand"
              color="white"
              fontSize="sm"
              fontWeight="500"
              borderRadius="10px"
              px="15px"
              py="5px"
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
            </Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
    );
  }
