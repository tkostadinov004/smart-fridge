import type { Allergen, AutonomyLevel, Category, FridgeEvent, OrderStatus, Payment, PaymentType } from "../api/types";

export const CATEGORIES: Record<Category, string> = {
  DAIRY: "Млечни",
  EGGS: "Яйца",
  MEAT_FISH: "Месо и риба",
  FRUIT_VEG: "Плодове и зеленчуци",
  BAKERY: "Хляб и тестени",
  PANTRY: "Основни продукти",
  DRINKS: "Напитки",
  SWEETS: "Сладки",
  ALCOHOL: "Алкохол",
  OTHER: "Други",
};

export const ALLERGENS: Record<Allergen, string> = {
  GLUTEN: "Глутен",
  MILK: "Мляко",
  EGGS: "Яйца",
  NUTS: "Ядки",
  FISH: "Риба",
  SOY: "Соя",
};

export const PAYMENT_TYPES: Record<PaymentType, string> = {
  WALLET: "Портфейл",
  CARD: "Карта",
  CASH: "В брой при доставка",
};

export const LEVELS: Record<AutonomyLevel, { label: string; text: string }> = {
  MANUAL: { label: "Ръчно", text: "Системата подготвя поръчките, а вие одобрявате всяка." },
  SEMI_AUTO: { label: "Полуавтоматично", text: "Малките поръчки тръгват сами, по-големите чакат вас." },
  AUTONOMOUS: { label: "Автономно", text: "Всичко в границите на правилата се плаща само." },
};

export function statusLabel(status: OrderStatus, payment: PaymentType | null): string {
  switch (status) {
    case "AWAITING_APPROVAL": return "Чака одобрение";
    case "SCHEDULED": return "Ще тръгне сама";
    case "PAYMENT_FAILED": return "Отказано плащане";
    case "PAID": return payment === "CASH" ? "Потвърдена" : "Платена";
    case "SHIPPED": return "Изпратена";
    case "DELIVERED": return "Доставена";
    case "CANCELLED": return "Отказана";
  }
}

export const OPERATIONS: Record<Payment["operation"], string> = {
  TOP_UP: "Зареждане",
  AUTHORIZE: "Блокиране",
  CAPTURE: "Таксуване",
  VOID: "Освобождаване",
  REFUND: "Връщане",
};

export const EVENTS: Record<FridgeEvent["type"], string> = {
  ADDED: "сложи",
  CONSUMED: "извади",
  REMOVED: "изхвърли",
  DELIVERED: "прие от доставка",
  CORRECTED: "коригира на",
};
