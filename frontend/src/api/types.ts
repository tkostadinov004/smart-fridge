export type Role = "OWNER" | "MEMBER";
export type Category =
  | "DAIRY"
  | "EGGS"
  | "MEAT_FISH"
  | "FRUIT_VEG"
  | "BAKERY"
  | "PANTRY"
  | "DRINKS"
  | "SWEETS"
  | "ALCOHOL"
  | "OTHER";
export type Allergen = "GLUTEN" | "MILK" | "EGGS" | "NUTS" | "FISH" | "SOY";
export type AutonomyLevel = "MANUAL" | "SEMI_AUTO" | "AUTONOMOUS";
export type GroupingMode = "IMMEDIATE" | "GROUPED";
export type PaymentType = "WALLET" | "CARD" | "CASH";
export type RefillMode = "UP_TO" | "FIXED";
export type OrderStatus =
  | "AWAITING_APPROVAL"
  | "SCHEDULED"
  | "PAYMENT_FAILED"
  | "PAID"
  | "SHIPPED"
  | "DELIVERED"
  | "CANCELLED";
export type VesselShape = "CARTON" | "BOTTLE" | "JAR" | "TRAY" | "BAG" | "BOX";

export interface Me {
  id: string;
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
  members: { id: string; name: string; email: string; role: Role }[];
}

export interface Product {
  id: string;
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
  id: string;
  brand: string | null;
  quantity: number;
  addedAt: string;
  expiresOn: string | null;
}

export interface Stock {
  productId: string;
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

export interface FridgeChange {
  newOrderIds: string[];
}

export interface FridgeEvent {
  id: string;
  product: string;
  unit: string;
  type: "ADDED" | "CONSUMED" | "REMOVED" | "DELIVERED" | "CORRECTED";
  quantity: number;
  actor: string;
  note: string | null;
  at: string;
}

export interface OrderSummary {
  id: string;
  status: OrderStatus;
  origin: "AUTO" | "MANUAL";
  createdBy: string | null;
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
  id: string;
  productId: string;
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
  id: string;
  orderId: string | null;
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
    productId: string;
    product: string;
    unit: string;
    quantity: number;
    onOrder: number;
    snoozedUntil: string | null;
  }[];
  items: {
    id: string;
    productId: string;
    product: string;
    unit: string;
    quantity: number;
    status: "PROPOSED" | "ACCEPTED" | "ORDERED";
    addedBy: string;
    note: string | null;
    orderId: string | null;
  }[];
  quotes: {
    merchantId: string;
    merchant: string;
    found: number;
    available: { product: string; brand: string; cost: number }[];
    missing: string[];
    subtotal: number;
    fee: number;
    total: number;
    deliveryHours: number;
    minOrder: number;
    belowMinimum: boolean;
  }[];
  recommendation: string | null;
}

export interface Recipe {
  id: string;
  name: string;
  instructions: string | null;
  ingredients: {
    productId: string;
    product: string;
    unit: string;
    quantity: number;
    available: number;
  }[];
  ready: boolean;
}

export interface Plan {
  id: string;
  recipeId: string | null;
  productId: string | null;
  title: string;
  quantity: number | null;
  unit: string | null;
  plannedFor: string;
  createdBy: string;
}

export interface Merchant {
  id: string;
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
  allowedMerchantIds: string[];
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
  id: string;
  type: string;
  title: string;
  body: string;
  orderId: string | null;
  createdAt: string;
  read: boolean;
}

export interface AuditEntry {
  id: string;
  actor: string;
  action: string;
  detail: string;
  orderId: string | null;
  at: string;
}
