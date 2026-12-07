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
    useColorModeValue,
  } from '@chakra-ui/react';
  import { useState, useEffect } from 'react';
import FormInput from 'components/fields/FormInput';
  
  const AppartmentModal = ({ isOpen, onClose, userData}) => {
    console.log("log : ", userData)
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const [formData, setFormData] = useState({
       apartmentNumber: '', 
       roomNumber: '', 
       floor: '' , 
       area: '', 
       dateCreated: '',
    });
    useEffect(() => {
      console.log("userData in useEffect:", userData); // Kiểm tra dữ liệu truyền vào
        setFormData(userData);
    }, [userData]);
  
    const handleChange = (e) => {
      const { name, value } = e.target;
      setFormData((prev) => ({ ...prev, [name]: value }));
    };
  
    return (
      <Modal isOpen={isOpen} onClose={onClose} size="5xl">
        <ModalOverlay />
        <ModalContent>
          <ModalHeader>
               'Your Apartment Detail'
  
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
            <Flex direction="row" w="100%" gap="20px">
              <Box flex="1">
                <FormControl>
                      <FormInput
                        label="Apartment Number"
                        labelColor={textColor}
                        showRequired
                        isRequired
                        type="text"
                        name="apartmentNumber"
                        value={formData.apartmentNumber}
                        onChange={handleChange}
                        isReadOnly={true}
                      />
  
                      <FormInput
                        label="Room Number"
                        labelColor={textColor}
                        showRequired
                        isRequired
                        name="roomNumber"
                        value={formData.roomNumber}
                        onChange={handleChange}
                        isReadOnly={true}
                      />
  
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
                    isReadOnly={true}
                  />
  
                  <FormInput
                    label="Area (m²)"
                    labelColor={textColor}
                    showRequired
                    isRequired
                    name="area"
                    value={formData.area}
                    onChange={handleChange}
                    isReadOnly={true}
                  />

<FormInput
  label="Date Created"
  labelColor={textColor}
  showRequired
  isRequired
  name="dateCreated"
  value={formData.dateCreated}
  onChange={handleChange}
  isReadOnly={true}
/>

                </FormControl>
              </Box>
            </Flex>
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
  
