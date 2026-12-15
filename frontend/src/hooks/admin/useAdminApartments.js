import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { adminKeys } from 'services/adminKeys';
import {
  createApartment,
  createApartmentOwner,
  deleteApartment,
  listApartmentFloors,
  listApartmentOwners,
  listApartments,
  updateApartment,
  updateApartmentOwner,
} from 'services/residenceApi';

// Apartment hooks (M2-01..M2-04, M2-16/M2-17). The apartment/owner backend
// endpoints are 🟢 implemented per residence.md (API table :301-306, :309-311,
// Contract :332-431) — mock-verified here and live-smoked 2026-12-14 (see PROGRESS M2 evidence);
// transport lives in
// services/residenceApi.js. All mutations invalidate adminKeys.apartments.root
// (owners are nested under it).

export function useApartmentsQuery(params) {
  return useQuery({
    queryKey: adminKeys.apartments.list(params),
    queryFn: () => listApartments(params),
  });
}

export function useApartmentFloorsQuery() {
  return useQuery({
    queryKey: adminKeys.apartments.floors,
    queryFn: () => listApartmentFloors(),
  });
}

export function useApartmentMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.apartments.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.reports.root });
  };

  return {
    create: useMutation({
      mutationFn: (payload) => createApartment(payload),
      onSuccess: invalidate,
    }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updateApartment(id, payload),
      onSuccess: invalidate,
    }),
    remove: useMutation({
      mutationFn: (id) => deleteApartment(id),
      onSuccess: invalidate,
    }),
  };
}

export function useApartmentOwnersQuery(apartmentId, params) {
  return useQuery({
    queryKey: adminKeys.apartments.owners(apartmentId, params),
    queryFn: () => listApartmentOwners(apartmentId, params),
    enabled: Boolean(apartmentId),
  });
}

export function useApartmentOwnerMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: adminKeys.apartments.root });
    queryClient.invalidateQueries({ queryKey: adminKeys.reports.root });
  };

  return {
    create: useMutation({
      mutationFn: ({ apartmentId, payload }) =>
        createApartmentOwner(apartmentId, payload),
      onSuccess: invalidate,
    }),
    update: useMutation({
      mutationFn: ({ id, payload }) => updateApartmentOwner(id, payload),
      onSuccess: invalidate,
    }),
  };
}
