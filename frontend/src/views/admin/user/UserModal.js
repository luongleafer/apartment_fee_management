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
    Spinner,
  } from '@chakra-ui/react';
  import { useState, useEffect } from 'react';
  import * as React from 'react';
  import { WarningIcon } from '@chakra-ui/icons';
  import { MdCheckCircle } from 'react-icons/md';
import FormInput from 'components/fields/FormInput';
import FormSelect from 'components/fields/FormSelect';
  
  const UserModal = ({ isOpen, onClose, mode, userData, onSubmit, error }) => {
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const [formData, setFormData] = React.useState({
      ...(mode === 'create'
        ? { name: '', email: '', password: '', status: 'THUONGTRU', phone: '' }
        : {}),
      ...(mode === 'edit' ? { status: 'THUONGTRU' } : {}),
      phone: '',
      ...(mode !== 'view' ? { role: 'ADMIN' } : { status: 'THUONGTRU' }),
      fullName: '',
      age: '',
      apartmentNumbers: '',
    });
    const [isSubmitting, setIsSubmitting] = React.useState(false);
    const [submitSuccess, setSubmitSuccess] = React.useState(false);
    const [isFormValid, setIsFormValid] = React.useState(false);
  
    React.useEffect(() => {
      if (mode === 'edit' || mode === 'view') {
        setFormData({
          fullName: userData.fullName || '',
          age: userData.age || '',
          phone: userData.phone || '',
          role: userData.role || 'ADMIN',
          status: userData.status || 'THUONGTRU',
          apartmentNumbers: Array.isArray(userData.apartmentNumbers)
            ? userData.apartmentNumbers.join(',')
            : userData.apartmentNumbers || '',
          ...(mode === 'view' ? { email: userData.email || '' } : {}),
        });
      } else {
        setFormData({
          name: '',
          email: '',
          password: '',
          phone: '',
          role: 'ADMIN',
          fullName: '',
          age: '',
          status: 'THUONGTRU',
          apartmentNumbers: '',
        });
      }
      setIsSubmitting(false);
      setSubmitSuccess(false);
    }, [mode, userData, isOpen]);
  
    React.useEffect(() => {
      const validateForm = () => {
        if (mode === 'create') {
          return (
            formData.name.trim() !== '' &&
            formData.email.trim() !== '' &&
            formData.password.trim() !== '' &&
            formData.phone.trim() !== '' &&
            formData.fullName.trim() !== '' &&
            formData.age !== '' && !isNaN(formData.age) &&
            formData.apartmentNumbers.trim() !== '' &&
            formData.status !== ''
          );
        } else if (mode === 'edit') {
          return (
            formData.fullName.trim() !== '' &&
            formData.age !== '' && !isNaN(formData.age) &&
            formData.phone.trim() !== '' &&
            formData.apartmentNumbers.trim() !== '' &&
            formData.status !== '' &&
            formData.role !== ''
          );
        }
        return true;
      };
      setIsFormValid(validateForm());
    }, [formData, mode]);
  
    const handleChange = (e) => {
      const { name, value } = e.target;
      setFormData((prev) => ({ ...prev, [name]: value }));
    };
  
    const handleSubmit = async (e) => {
      e.preventDefault();
      if (!isFormValid) return;
      setIsSubmitting(true);
      const success = await onSubmit(formData);
      if (success) {
        setSubmitSuccess(true);
        setTimeout(() => {
          setIsSubmitting(false);
          setSubmitSuccess(false);
          onClose();
        }, 1000);
      } else {
        setIsSubmitting(false);
      }
    };
  
    return (
      <Modal isOpen={isOpen} onClose={onClose} size="5xl">
        <ModalOverlay />
        <ModalContent>
          <ModalHeader>
            {mode === 'create'
              ? 'Create User'
              : mode === 'edit'
                ? 'Edit User'
                : 'User Details'}
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
            <form onSubmit={handleSubmit}>
              <Flex direction="row" w="100%" gap="20px">
                <Box flex="1">
                  <FormControl>
                    {mode === 'create' && (
                      <>
                        <FormInput
                          label="Username"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="text"
                          name="name"
                          value={formData.name}
                          onChange={handleChange}
                          isReadOnly={mode === 'view'}
                        />
                        <FormInput
                          label="Password"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="password"
                          name="password"
                          value={formData.password}
                          onChange={handleChange}
                        />
                        <FormInput
                          label="Email"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="email"
                          name="email"
                          value={formData.email}
                          onChange={handleChange}
                          isReadOnly={mode === 'view'}
                        />
                        <FormInput
                          label="Phone"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="tel"
                          name="phone"
                          value={formData.phone}
                          onChange={handleChange}
                          isReadOnly={mode === 'view'}
                        />
                      </>
                    )}
                    {(mode === 'edit' || mode === 'view') && (
                      <>
                        <FormInput
                          label="Phone"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="tel"
                          name="phone"
                          value={formData.phone}
                          onChange={handleChange}
                          isReadOnly={mode === 'view'}
                        />
                      </>
                    )}
                    {(mode === 'create' || mode === 'edit') && (
                      <>
                        <FormSelect
                          label="Role"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          name="role"
                          value={formData.role}
                          onChange={handleChange}
                          isDisabled={mode === 'view'}
                        >
                          <option value="ADMIN">ADMIN</option>
                          <option value="USER">USER</option>
                        </FormSelect>
                      </>
                    )}
                    {mode === 'view' && userData.email && (
                      <>
                        <FormInput
                          label="Email"
                          labelColor={textColor}
                          showRequired
                          isRequired
                          type="email"
                          name="email"
                          value={formData.email}
                          onChange={handleChange}
                          isReadOnly={true}
                        />
                      </>
                    )}
                  </FormControl>
                </Box>
                <Box flex="1">
                  <FormControl>
                    <FormInput
                      label="Full name"
                      labelColor={textColor}
                      showRequired
                      isRequired
                      name="fullName"
                      value={formData.fullName}
                      onChange={handleChange}
                      isReadOnly={mode === 'view'}
                    />
                    <FormInput
                      label="Age"
                      labelColor={textColor}
                      showRequired
                      isRequired
                      type="number"
                      name="age"
                      value={formData.age}
                      onChange={handleChange}
                      isReadOnly={mode === 'view'}
                    />
                    <FormSelect
                      label="Status"
                      labelColor={textColor}
                      showRequired
                      isRequired
                      name="status"
                      value={formData.status}
                      onChange={handleChange}
                      isDisabled={mode === 'view'}
                    >
                      <option value="THUONGTRU">THUONGTRU</option>
                      <option value="TAMTRU">TAMTRU</option>
                      <option value="TAMVANG">TAMVANG</option>
                    </FormSelect>
                    <FormInput
                      label="Apartment Numbers"
                      labelColor={textColor}
                      showRequired
                      isRequired
                      type="text"
                      name="apartmentNumbers"
                      value={formData.apartmentNumbers}
                      onChange={handleChange}
                      isReadOnly={mode === 'view'}
                    />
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
            </form>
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
                onClick={handleSubmit}
                isDisabled={isSubmitting || !isFormValid}
                leftIcon={
                  isSubmitting ? (
                    <Spinner size="sm" />
                  ) : submitSuccess ? (
                    <MdCheckCircle />
                  ) : null
                }
              >
                {isSubmitting ? 'Saving...' : submitSuccess ? 'Success' : 'Save'}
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
              ml={3}
            >
              Close
            </Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
    );
  };
  
  export default UserModal;
