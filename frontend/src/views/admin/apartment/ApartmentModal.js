import {
  Modal,
  ModalOverlay,
  ModalContent,
  ModalHeader,
  ModalBody,
  ModalFooter,
  ModalCloseButton,
  Button,
  FormControl,
  Flex,
  Box,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import { useState, useEffect } from 'react';
import { WarningIcon } from '@chakra-ui/icons';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';

const AppartmentModal = ({ isOpen, onClose, mode, userData, onSubmit, error }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [formData, setFormData] = useState({
      ...(mode !== 'view' ? { apartmentNumber: '' } : {}),
      ...(mode !== 'view' ? { roomNumber: '' } : {}),
      ...(mode !== 'view' ? { floor: '' } : {}),
      ...(mode !== 'view' ? { area: '' } : {}),
      ...(mode !== 'view' ? { type: '' } : {}),
      ...(mode !== 'view' ? { status: '' } : {}),
      ...(mode === 'view' ? { residents: '' } : {}),
  });

  useEffect(() => {
      console.log("userData in useEffect:", userData);
      if (mode === 'edit' || mode === 'view') {
          setFormData(userData);
      } else {
          setFormData({
              ...(mode !== 'view' ? { apartmentNumber: '' } : {}),
              ...(mode !== 'view' ? { roomNumber: '' } : {}),
              ...(mode !== 'view' ? { floor: '' } : {}),
              ...(mode !== 'view' ? { area: '' } : {}),
              ...(mode !== 'view' ? { type: '' } : {}),
              ...(mode !== 'view' ? { status: '' } : {}),
              ...(mode === 'view' ? { residents: '' } : {}),
          });
      }
  }, [mode, userData]);

  const handleChange = (e) => {
      const { name, value } = e.target;
      setFormData((prev) => ({ ...prev, [name]: value }));
  };

  return (
      <Modal isOpen={isOpen} onClose={onClose} size="5xl">
          <ModalOverlay />
          <ModalContent>
              <ModalHeader>
                  {mode === 'create'
                      ? 'Create Apartment'
                      : mode === 'edit'
                      ? 'Edit Apartment'
                      : 'Apartment Details'}
              </ModalHeader>
              <ModalCloseButton />
              <ModalBody>
                  <Flex direction="row" w="100%" gap="20px">
                      <Box flex="1">
                          <FormControl>
                              {mode !== 'view' && (
                                  <>
                                      <FormInput
                                        label="Apartment Number"
                                        labelColor={textColor}
                                        showRequired
                                        isRequired
                                        type="text"
                                        name="apartmentNumber"
                                        value={formData.apartmentNumber}
                                        onChange={handleChange}
                                        isReadOnly={mode === 'edit'}
                                      />
                                  </>
                              )}

                              {mode !== 'view' && (
                                  <>
                                      <FormInput
                                        label="Room Number"
                                        labelColor={textColor}
                                        showRequired
                                        isRequired
                                        name="roomNumber"
                                        value={formData.roomNumber}
                                        onChange={handleChange}
                                      />
                                  </>
                              )}

                              {mode !== 'view' ? (
                                  <>
                                      <FormSelect
                                        label="Type"
                                        labelColor={textColor}
                                        showRequired
                                        isRequired
                                        name="type"
                                        value={formData.type}
                                        onChange={handleChange}
                                        placeholder="Select type"
                                      >
                                        <option value="PENHOUSE">PENHOUSE</option>
                                        <option value="STANDARD">STANDARD</option>
                                        <option value="KIOT">KIOT</option>
                                      </FormSelect>
                                  </>
                              ) : (
                                  <>
                                      <FormInput
                                        label="Type"
                                        labelColor={textColor}
                                        name="type"
                                        value={formData.type}
                                        isReadOnly={true}
                                      />
                                  </>
                              )}
                          </FormControl>
                      </Box>

                      <Box flex="1">
                          <FormControl>
                              <FormInput
                                label="Floor"
                                labelColor={textColor}
                                showRequired
                                isRequired
                                name="floor"
                                value={formData.floor}
                                onChange={handleChange}
                                isReadOnly={mode === 'view'}
                              />

                              <FormInput
                                label="Area (m²)"
                                labelColor={textColor}
                                showRequired
                                isRequired
                                name="area"
                                value={formData.area}
                                onChange={handleChange}
                                isReadOnly={mode === 'view'}
                              />

                              {mode !== 'view' ? (
                                  <>
                                      <FormSelect
                                        label="Status"
                                        labelColor={textColor}
                                        showRequired
                                        isRequired
                                        name="status"
                                        value={formData.status}
                                        onChange={handleChange}
                                        placeholder="Select status"
                                      >
                                        <option value="OCCUPIED">OCCUPIED</option>
                                        <option value="RENT">RENT</option>
                                        <option value="VACANT">VACANT</option>
                                      </FormSelect>
                                  </>
                              ) : (
                                  <>
                                      <FormInput
                                        label="Status"
                                        labelColor={textColor}
                                        name="status"
                                        value={formData.status}
                                        isReadOnly={true}
                                      />
                                  </>
                              )}

                              {error && (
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
                          </FormControl>
                      </Box>
                  </Flex>
              </ModalBody>

              <ModalFooter>
                  {mode !== 'view' && (
                      <Button
                          variant="darkBrand"
                          color="white"
                          fontSize="sm"
                          fontWeight="500"
                          borderRadius="10px"
                          px="15px"
                          py="5px"
                          onClick={() => onSubmit(formData)}
                      >
                          Save
                      </Button>
                  )}
                  <Button
                      variant="whiteBrand"
                      color="dark"
                      fontSize="sm"
                      fontWeight="500"
                      borderRadius="10px"
                      px="15px"
                      py="5px"
                      onClick={onClose}
                  >
                      Close
                  </Button>
              </ModalFooter>
          </ModalContent>
      </Modal>
  );
};

export default AppartmentModal;
