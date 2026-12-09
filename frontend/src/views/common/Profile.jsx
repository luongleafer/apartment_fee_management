import { Box, Grid } from "@chakra-ui/react";
import { useEffect, useState } from "react";
import Banner from "components/profile/Banner";
import General from "components/profile/General";
import ApartmentList from "components/profile/ApartmentList";
import banner from "assets/img/auth/banner.png";
import avatar from "assets/img/avatars/avatar-default.png";
import api from "services/apiConfig";

export default function Profile({ job }) {
  const [user, setUser] = useState({});
  const [apartmentNumbers, setApartmentNumbers] = useState([]);

  // Trang Profile là nơi duy nhất gọi /user/home, sau đó chia sẻ dữ liệu cho
  // General và ApartmentList để tránh gọi trùng endpoint.
  useEffect(() => {
    let active = true;

    api
      .get('/user/home')
      .then((response) => {
        if (!active) return;
        const resident = response.data?.resident || {};
        setUser(resident);
        setApartmentNumbers(resident.apartmentNumbers || []);
      })
      .catch((error) => {
        console.error('Error fetching user data:', error);
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      <Grid
        templateColumns={{ base: "1fr", lg: "1fr 1fr" }}
        templateRows={{ base: "repeat(2, auto)", lg: "1fr" }}
        gap={{ base: "20px", xl: "20px" }}
      >
        <Banner
          gridArea="1 / 1 / 2 / 2"
          banner={banner}
          avatar={avatar}
          name="Resident of BlueMoon Apartment"
          job={job}
          posts="17"
          followers="9.7k"
          following="274"
        />
        <General
          user={user}
          gridArea={{ base: "2 / 1 / 3 / 2", lg: "1 / 2 / 2 / 3" }}
          minH="365px"
          pe="20px"
        />
        <ApartmentList
          apartmentNumbers={apartmentNumbers}
          gridArea={{ base: "3 / 1 / 4 / 2", lg: "1 / 2 / 2 / 3" }}
          maxW="300px"
        />
      </Grid>
    </Box>
  );
}
