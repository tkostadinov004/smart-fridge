import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { orderCode } from "../ui/format";
import { useToast } from "../ui/Toast";
import { api } from "./client";
import type {
  AppNotification, AuditEntry, FridgeChange, FridgeEvent, Household, Me, Money, Order, OrderSummary, Plan, Policy,
  Product, Recipe, ShoppingList, Stock,
} from "./types";

const LIVE = { refetchInterval: 8000 };

export const useMe = (enabled: boolean) => useQuery({ queryKey: ["me"], queryFn: () => api.get<Me>("/me"), enabled });
export const useStock = () => useQuery({ queryKey: ["fridge"], queryFn: () => api.get<Stock[]>("/fridge"), ...LIVE });
export const useProducts = () => useQuery({ queryKey: ["products"], queryFn: () => api.get<Product[]>("/products") });
export const useOrders = () => useQuery({ queryKey: ["orders"], queryFn: () => api.get<OrderSummary[]>("/orders"), ...LIVE });
export const useOrder = (id: string) =>
  useQuery({ queryKey: ["orders", id], queryFn: () => api.get<Order>(`/orders/${id}`), ...LIVE });
export const useShopping = () => useQuery({ queryKey: ["shopping"], queryFn: () => api.get<ShoppingList>("/shopping") });
export const useRecipes = () => useQuery({ queryKey: ["recipes"], queryFn: () => api.get<Recipe[]>("/recipes") });
export const usePlans = () => useQuery({ queryKey: ["plans"], queryFn: () => api.get<Plan[]>("/plans") });
export const usePolicy = () => useQuery({ queryKey: ["policy"], queryFn: () => api.get<Policy>("/policy") });
export const useMoney = () => useQuery({ queryKey: ["money"], queryFn: () => api.get<Money>("/money"), ...LIVE });
export const useNotifications = () =>
  useQuery({ queryKey: ["notifications"], queryFn: () => api.get<AppNotification[]>("/notifications"), ...LIVE });
export const useEvents = () => useQuery({ queryKey: ["events"], queryFn: () => api.get<FridgeEvent[]>("/fridge/events") });
export const useAudit = () => useQuery({ queryKey: ["audit"], queryFn: () => api.get<AuditEntry[]>("/audit") });
export const useHousehold = () => useQuery({ queryKey: ["household"], queryFn: () => api.get<Household>("/household") });

export function useAction<TInput = void, TResult = unknown>(
  run: (input: TInput) => Promise<TResult>,
  options: { success?: string | ((result: TResult, input: TInput) => string); quiet?: boolean } = {},
) {
  const client = useQueryClient();
  const toast = useToast();
  return useMutation<TResult, Error, TInput>({
    mutationFn: run,
    onSuccess: async (result, input) => {
      const orderIds = (result as FridgeChange | undefined)?.newOrderIds ?? [];
      const message = typeof options.success === "function" ? options.success(result, input) : options.success;
      if (orderIds.length > 0) {
        toast.show({
          message: `${message ? `${message} ` : ""}Created order #${orderIds.map(orderCode).join(", #")}.`,
          link: { to: `/orders/${orderIds[0]}`, label: "View order" },
        });
      } else if (message) {
        toast.show({ message });
      }
      await client.invalidateQueries();
    },
    onError: (error) => {
      if (!options.quiet) toast.show({ message: error.message, error: true });
    },
  });
}
