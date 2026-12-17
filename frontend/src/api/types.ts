// Типовете отговарят на backend/src/main/java/bg/smartfridge/web/Views.java

export type Role = "OWNER" | "MEMBER";
export type Category =
  | "DAIRY" | "EGGS" | "MEAT_FISH" | "FRUIT_VEG" | "BAKERY" | "PANTRY" | "DRINKS" | "SWEETS" | "ALCOHOL" | "OTHER";
export type Allergen = "GLUTEN" | "MILK" | "EGGS" | "NUTS" | "FISH" | "SOY";
export type AutonomyLevel = "MANUAL" | "SEMI_AUTO" | "AUTONOMOUS";
export type GroupingMode = "IMMEDIATE" | "GROUPED";
export type PaymentType = "WALLET" | "CARD" | "CASH";
export type RefillMode = "UP_TO" | "FIXED";
export type OrderStatus =
  | "AWAITING_APPROVAL" | "SCHEDULED" | "PAYMENT_FAILED" | "PAID" | "SHIPPED" | "DELIVERED" | "CANCELLED";
export type VesselShape = "CARTON" | "BOTTLE" | "JAR" | "TRAY" | "BAG" | "BOX";

export interface Me {
  id: number;
  name: string;
  email: string;
  role: Role;
  householdName: string;
  address: string;
}

export interface Session {
  token: string;
  me: Me;
}

export interface Household {
  name: string;
  address: string;
  inviteCode: string | null;
  members: { id: number; name: string; email: string; role: Role }[];
}

export interface Product {
  id: number;
  name: string;
  category: Category;
  unit: string;
  barcode: string | null;
  vessel: VesselShape;
  ageRestricted: boolean;
  allergens: Allergen[];
  shelfLifeDays: number;
  brands: string[];
}

export interface StockRule {
  minQuantity: number;
  refillMode: RefillMode;
  refillAmount: number;
  maxUnitPrice: number | null;
  brands: string[];
  snoozedUntil: string | null;
}

export interface Batch {
  id: number;
  brand: string | null;
  quantity: number;
  addedAt: string;
  expiresOn: string | null;
}

export interface Stock {
  productId: number;
  name: string;
  category: Category;
  unit: string;
  vessel: VesselShape;
  quantity: number;
  fullQuantity: number;
  onOrder: number;
  low: boolean;
  nearestExpiry: string | null;
  daysLeft: number | null;
  rule: StockRule | null;
  batches: Batch[];
}

/** Поръчките, които едно действие в хладилника е задействало. */
export interface FridgeChange {
  newOrderIds: number[];
}

export interface FridgeEvent {
  id: number;
  product: string;
  unit: string;
  type: "ADDED" | "CONSUMED" | "REMOVED" | "DELIVERED" | "CORRECTED";
  quantity: number;
  actor: string;
  note: string | null;
  at: string;
}

export interface OrderSummary {
  id: number;
  status: OrderStatus;
  origin: "AUTO" | "MANUAL";
  merchant: string;
  triggerNote: string;
  total: number;
  chargedTotal: number | null;
  refundedTotal: number;
  paymentType: PaymentType | null;
  createdAt: string;
  reviewUntil: string | null;
  deliveredAt: string | null;
}

export interface OrderLine {
  id: number;
  productId: number;
  product: string;
  unit: string;
  brand: string;
  packSize: number;
  packPrice: number;
  packs: number;
  deliveredPacks: number | null;
  refundedPacks: number;
  reason: string;
}

export interface Payment {
  id: number;
  orderId: number | null;
  operation: "TOP_UP" | "AUTHORIZE" | "CAPTURE" | "VOID" | "REFUND";
  method: PaymentType;
  amount: number;
  succeeded: boolean;
  message: string | null;
  at: string;
}

export interface Order {
  summary: OrderSummary;
  decisionNote: string;
  failureNote: string | null;
  paymentAttempts: number;
  approvedBy: string | null;
  receiptNumber: string | null;
  subtotal: number;
  deliveryFee: number;
  deliveryHours: number;
  placedAt: string | null;
  shippedAt: string | null;
  closedAt: string | null;
  lines: OrderLine[];
  checks: { code: string; passed: boolean; message: string }[];
  payments: Payment[];
}

export interface ShoppingList {
  low: {
    productId: number;
    product: string;
    unit: string;
    quantity: number;
    onOrder: number;
    snoozedUntil: string | null;
  }[];
  items: {
    id: number;
    productId: number;
    product: string;
    unit: string;
    quantity: number;
    status: "PROPOSED" | "ACCEPTED" | "ORDERED";
    addedBy: string;
    note: string | null;
    orderId: number | null;
  }[];
  quotes: {
    merchantId: number;
    merchant: string;
    found: number;
    missing: string[];
    subtotal: number;
    fee: number;
    total: number;
    deliveryHours: number;
    minOrder: number;
    belowMinimum: boolean;
  }[];
}

export interface Recipe {
  id: number;
  name: string;
  instructions: string | null;
  ingredients: { productId: number; product: string; unit: string; quantity: number; available: number }[];
  ready: boolean;
}

export interface Plan {
  id: number;
  recipeId: number | null;
  productId: number | null;
  title: string;
  quantity: number | null;
  unit: string | null;
  plannedFor: string;
  createdBy: string;
}

export interface Merchant {
  id: number;
  name: string;
  deliveryFee: number;
  freeDeliveryFrom: number;
  minOrder: number;
  deliveryHours: number;
}

export interface Policy {
  autonomyLevel: AutonomyLevel;
  semiAutoLimit: number;
  orderLimit: number;
  dailyBudget: number;
  monthlyBudget: number;
  maxPriceIncreasePct: number;
  groupingMode: GroupingMode;
  groupMinItems: number;
  groupMinTotal: number | null;
  reviewWindowMinutes: number;
  instantDelivery: boolean;
  vacationUntil: string | null;
  mandateActive: boolean;
  mandateGivenAt: string | null;
  paymentType: PaymentType;
  cardLabel: string | null;
  allowedMerchantIds: number[];
  allowedCategories: Category[];
  avoidedAllergens: Allergen[];
  merchants: Merchant[];
}

export interface Money {
  wallet: { balance: number; held: number; available: number };
  spentToday: number;
  dailyBudget: number;
  spentThisMonth: number;
  monthlyBudget: number;
  byCategory: { category: string; amount: number }[];
  byMonth: { month: string; amount: number }[];
  payments: Payment[];
}

export interface AppNotification {
  id: number;
  type: string;
  title: string;
  body: string;
  orderId: number | null;
  createdAt: string;
  read: boolean;
}

export interface AuditEntry {
  id: number;
  actor: string;
  action: string;
  detail: string;
  orderId: number | null;
  at: string;
}
