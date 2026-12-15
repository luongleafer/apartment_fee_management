import React from 'react';
import {
  Box,
  SimpleGrid,
  Text,
  FormLabel,
  useColorModeValue,
  Icon,
} from '@chakra-ui/react';
import { InfoIcon, CheckCircleIcon } from '@chakra-ui/icons';
import ReportSummaryCards from 'views/admin/reporting/ReportSummaryCards';

const HomePage = () => {
  const textColor = useColorModeValue('gray.800', 'white');

  return (
    <Box minH="100vh" bg="gray.100" py={8} px={4} mt={16}>
      <SimpleGrid
        columns={{ base: 1, md: 2 }}
        templateColumns={{ base: '1fr', md: '3fr 1fr' }}
        spacing={6}
        maxW="1200px"
        mx="auto"
      >
        {/* Introduction Section with Images */}
        <Box
          gridColumn={{ base: '1 / -1', md: '1 / -1' }}
          bg="white"
          borderRadius="2xl"
          shadow="lg"
          p={6}
        >
          <FormLabel
            display="flex"
            ms="4px"
            fontSize="sm"
            fontWeight="500"
            color={textColor}
            mb="8px"
            justifyContent="center"
            alignItems="center"
          >
            <Icon as={InfoIcon} w={6} h={6} mr={2} color="blue.500" />
            <Text fontSize="2xl" fontWeight="700">
              Giới thiệu về BlueMoon
            </Text>
          </FormLabel>
          <Text color="gray.600" lineHeight="relaxed" mb={4}>
            Chung cư <strong>BlueMoon</strong> tọa lạc ngay ngã tư Văn Phú, được
            khởi công xây dựng năm 2021 và hoàn thành vào năm 2023.
            <br />
            <br />
            <strong>Tính năng nổi bật:</strong>
            <Box as="ul" pl={6} listStyleType="none">
              <li>
                <Box display="flex" alignItems="center">
                  <Icon
                    as={CheckCircleIcon}
                    w={4}
                    h={4}
                    mr={2}
                    color="green.500"
                  />
                  Hệ thống an ninh 24/7 với camera giám sát và đội ngũ bảo vệ
                  chuyên nghiệp.
                </Box>
              </li>
              <li>
                <Box display="flex" alignItems="center">
                  <Icon
                    as={CheckCircleIcon}
                    w={4}
                    h={4}
                    mr={2}
                    color="green.500"
                  />
                  Khu vui chơi trẻ em, phòng gym, hồ bơi và công viên xanh ngay
                  trong khuôn viên.
                </Box>
              </li>
              <li>
                <Box display="flex" alignItems="center">
                  <Icon
                    as={CheckCircleIcon}
                    w={4}
                    h={4}
                    mr={2}
                    color="green.500"
                  />
                  Hệ thống quản lý tòa nhà thông minh dành cho ban quản trị.
                </Box>
              </li>
              <li>
                <Box display="flex" alignItems="center">
                  <Icon
                    as={CheckCircleIcon}
                    w={4}
                    h={4}
                    mr={2}
                    color="green.500"
                  />
                  Gần các tiện ích công cộng như trường học, bệnh viện và trung
                  tâm thương mại.
                </Box>
              </li>
            </Box>
            <br />
            <strong>Lịch sử:</strong> BlueMoon được khởi công xây dựng năm 2021
            và hoàn thành vào năm 2023.
            <br />
            <br />
            <strong>Địa chỉ:</strong> Chung cư BlueMoon tọa lạc ngay ngã tư Văn
            Phú.
          </Text>
        </Box>
      </SimpleGrid>
    </Box>
  );
};

export default HomePage;
