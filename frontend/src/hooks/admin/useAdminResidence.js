import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  createHousehold,
  createResidenceChange,
  createResident,
  createTempAbsence,
  createTempResidence,
  listHouseholds,
  listResidents,
  listTempAbsences,
  listTempResidences,
  moveOutHousehold,
  updateHousehold,
  updateResident,
} from 'services/residenceApi';

// Residence hooks (M2-06..M2-12). Endpoints are 🟢 per
// docs/knowledge-base/modules/residence.md (mock-verified);
// transport lives in services/residenceApi.js.

export function useHouseholdsQuery(params) {
  return useQuery({
    queryKey: adminKeys.households.list(params),
    queryFn: () => listHouseholds(params),
  });
}

export function useResidentsQuery(params) {
  return useQuery({
    queryKey: adminKeys.residents.list(params),
    queryFn: () => listResidents(params),
  });
}

export function useTempResidencesQuery(params) {
  return useQuery({
    queryKey: adminKeys.tempResidences.list(params),
    queryFn: () => listTempResidences(params),
  });
}

export function useTempAbsencesQuery(params) {
  return useQuery({
    queryKey: adminKeys.tempAbsences.list(params),
    queryFn: () => listTempAbsences(params),
  });
}

export function useResidenceMutations() {
  const queryClient = useQueryClient();
  const invalidateHouseholds = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.households.root });
  const invalidateResidents = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.residents.root });
  const invalidateBoth = () => {
    invalidateHouseholds();
    invalidateResidents();
  };
  const invalidateApartments = () =>
    queryClient.invalidateQueries({ queryKey: adminKeys.apartments.root });
  // Household membership changes apartment derived status (OCCUPIED/VACANT).
  const invalidateHouseholdWithApartment = () => {
    invalidateBoth();
    invalidateApartments();
  };

  return {
    createHousehold: useMutation({
      mutationFn: (payload) => createHousehold(payload),
      onSuccess: invalidateHouseholdWithApartment,
    }),
    updateHousehold: useMutation({
      mutationFn: ({ id, payload }) => updateHousehold(id, payload),
      onSuccess: invalidateHouseholds,
    }),
    moveOutHousehold: useMutation({
      mutationFn: ({ id, payload, moveOutDate }) =>
        moveOutHousehold(id, payload ?? moveOutDate),
      onSuccess: invalidateHouseholdWithApartment,
    }),
    createResident: useMutation({
      mutationFn: ({ householdId, payload }) =>
        createResident(householdId, payload),
      onSuccess: invalidateBoth,
    }),
    updateResident: useMutation({
      mutationFn: ({ id, payload }) => updateResident(id, payload),
      onSuccess: invalidateBoth,
    }),
    // TRANSFER/HEAD_CHANGE/MOVE_OUT/DEATH can change household composition
    // or end a household (residence rule 7), so both roots are refreshed.
    createChange: useMutation({
      mutationFn: ({ residentId, payload }) =>
        createResidenceChange(residentId, payload),
      onSuccess: invalidateHouseholdWithApartment,
    }),
    createTempResidence: useMutation({
      mutationFn: (payload) => createTempResidence(payload),
      onSuccess: () =>
        queryClient.invalidateQueries({ queryKey: adminKeys.tempResidences.root }),
    }),
    createTempAbsence: useMutation({
      mutationFn: (payload) => createTempAbsence(payload),
      onSuccess: () =>
        queryClient.invalidateQueries({ queryKey: adminKeys.tempAbsences.root }),
    }),
  };
}
