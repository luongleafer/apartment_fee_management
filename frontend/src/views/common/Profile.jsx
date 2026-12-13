import { Box, Grid } from "@chakra-ui/react";
import Banner from "components/profile/Banner";
import General from "components/profile/General";
import ApartmentList from "components/profile/ApartmentList";
import FormErrors from "components/errors/FormErrors";
import banner from "assets/img/auth/banner.png";
import avatar from "assets/img/avatars/avatar-default.png";
import { useMeQuery } from "hooks/useMe";
import { getStoredUser } from "services/session";
import { parseApiError } from "services/apiErrors";

const ROLE_SUBTITLES = {
  ADMIN: "Bạn là quản trị viên",
  ACCOUNTANT: "Bạn là kế toán",
  STAFF: "Bạn là nhân viên",
};

export default function Profile({ job }) {
  const { data, error } = useMeQuery();
  const user = data || getStoredUser() || {};

  if (error && !data) {
    return (
      <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
        <FormErrors errors={parseApiError(error).message} />
      </Box>
    );
  }

  // Role-aware subtitle derived from the loaded /me user, not the static
  // route registry (which cannot know the current role).
  const subtitle = ROLE_SUBTITLES[user.role] || job || "";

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
          name={user.fullName || user.username || "Cư dân chung cư BlueMoon"}
          job={subtitle}
        />
        <General
          user={user}
          gridArea={{ base: "2 / 1 / 3 / 2", lg: "1 / 2 / 2 / 3" }}
          minH="365px"
          pe="20px"
        />
        {/* The /me DTO has no apartmentNumbers; the legacy panel stays until M5-01. */}
        <ApartmentList
          apartmentNumbers={[]}
          gridArea={{ base: "3 / 1 / 4 / 2", lg: "1 / 2 / 2 / 3" }}
          maxW="300px"
        />
      </Grid>
    </Box>
  );
}
