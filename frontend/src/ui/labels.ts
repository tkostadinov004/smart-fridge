import type { Allergen, AutonomyLevel, Category, FridgeEvent, OrderStatus, OrderSummary, Payment, PaymentType } from "../api/types";

export const CATEGORIES: Record<Category, string> = {
  DAIRY: "Dairy",
  EGGS: "Eggs",
  MEAT_FISH: "Meat and fish",
  FRUIT_VEG: "Fruit and vegetables",
  BAKERY: "Bread and bakery",
  PANTRY: "Pantry staples",
  DRINKS: "Drinks",
  SWEETS: "Sweets",
  ALCOHOL: "Alcohol",
  OTHER: "Other",
};

export const ALLERGENS: Record<Allergen, string> = {
  GLUTEN: "Gluten",
  MILK: "Milk",
  EGGS: "Eggs",
  NUTS: "Nuts",
  FISH: "Fish",
  SOY: "Soy",
};

export const PAYMENT_TYPES: Record<PaymentType, string> = {
  WALLET: "Wallet",
  CARD: "Card",
  CASH: "Cash on delivery",
};

export const LEVELS: Record<AutonomyLevel, { label: string; text: string }> = {
  MANUAL: { label: "Manual", text: "The system prepares orders and you approve each one." },
  SEMI_AUTO: { label: "Semi-automatic", text: "Small orders go out on their own; larger ones wait for you." },
  AUTONOMOUS: { label: "Autonomous", text: "Everything within the rules is paid for automatically." },
};

export const creatorLabel = (order: OrderSummary) =>
  order.origin === "AUTO" ? "ordered automatically" : `ordered by ${order.createdBy ?? "a person"}`;

export function statusLabel(status: OrderStatus, payment: PaymentType | null): string {
  switch (status) {
    case "AWAITING_APPROVAL": return "Awaiting approval";
    case "SCHEDULED": return "Scheduled";
    case "PAYMENT_FAILED": return "Payment declined";
    case "PAID": return payment === "CASH" ? "Confirmed" : "Paid";
    case "SHIPPED": return "Shipped";
    case "DELIVERED": return "Delivered";
    case "CANCELLED": return "Cancelled";
  }
}

export const OPERATIONS: Record<Payment["operation"], string> = {
  TOP_UP: "Top-up",
  AUTHORIZE: "Hold",
  CAPTURE: "Charge",
  VOID: "Release",
  REFUND: "Refund",
};

export const EVENTS: Record<FridgeEvent["type"], string> = {
  ADDED: "added",
  CONSUMED: "took out",
  REMOVED: "threw out",
  DELIVERED: "received from delivery",
  CORRECTED: "corrected to",
};
