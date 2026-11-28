// Mirrors of the backend DTOs (see /v3/api-docs). Money and quantities arrive as JSON numbers.

export type Role = 'ADMIN' | 'RECEPTION' | 'MECHANIC';

export interface CurrentUser {
  email: string;
  fullName: string;
  role: Role;
}

export interface LoginResponse {
  accessToken: string;
  expiresAt: string;
  user: CurrentUser;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

export interface Vehicle {
  id: number;
  plate: string;
  make: string;
  model: string;
  modelYear: number | null;
  vin: string | null;
  customerId: number;
  customerName: string;
}

export interface Customer {
  id: number;
  fullName: string;
  phone: string;
  email: string | null;
  taxId: string | null;
  vehicles: Vehicle[];
}

export type AppointmentStatus = 'SCHEDULED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type ServiceType = 'OIL_SERVICE' | 'BRAKES' | 'TYRES' | 'DIAGNOSTICS' | 'PRE_ITV_CHECK' | 'GENERAL_REPAIR';

export const SERVICE_TYPES: { value: ServiceType; label: string }[] = [
  { value: 'OIL_SERVICE', label: 'Oil service' },
  { value: 'BRAKES', label: 'Brakes' },
  { value: 'TYRES', label: 'Tyres' },
  { value: 'DIAGNOSTICS', label: 'Diagnostics' },
  { value: 'PRE_ITV_CHECK', label: 'Pre-ITV check' },
  { value: 'GENERAL_REPAIR', label: 'General repair' },
];

export interface Appointment {
  id: number;
  vehicleId: number;
  plate: string;
  vehicle: string;
  customerId: number;
  customerName: string;
  customerPhone: string;
  startsAt: string;
  endsAt: string;
  serviceType: ServiceType;
  notes: string | null;
  status: AppointmentStatus;
}

export interface Dashboard {
  date: string;
  scheduleDay: string;
  schedule: Appointment[];
  inProgress: number;
  revenueMonthToDate: number;
  lowStockParts: number;
  bays: number;
}

export interface Part {
  id: number;
  sku: string;
  name: string;
  stockQuantity: number;
  minStock: number;
  unitCost: number;
  salePrice: number;
  lowStock: boolean;
}

export type InvoiceStatus = 'ISSUED' | 'PAID';

export interface InvoiceSummary {
  id: number;
  number: string;
  issuedOn: string;
  customerId: number;
  customerName: string;
  total: number;
  status: InvoiceStatus;
}

export interface InvoiceLine {
  position: number;
  kind: 'LABOUR' | 'PART';
  partId: number | null;
  description: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface Invoice extends Omit<InvoiceSummary, 'customerId' | 'customerName'> {
  appointmentId: number | null;
  customerId: number;
  customerName: string;
  customerTaxId: string | null;
  lines: InvoiceLine[];
  subtotal: number;
  vatRate: number;
  vatAmount: number;
  paidAt: string | null;
}

export interface IssueInvoiceRequest {
  appointmentId: number;
  labour: { description: string; hours: number; hourlyRate: number }[];
  parts: { partId: number; quantity: number }[];
}

export type MatchMethod = 'SKU' | 'NAME' | 'MANUAL' | 'NONE';

export interface DeliveryNoteLine {
  id: number;
  position: number;
  supplierSku: string | null;
  description: string;
  quantity: number;
  unitPrice: number;
  matchedPartId: number | null;
  matchedPartSku: string | null;
  matchedPartName: string | null;
  matchMethod: MatchMethod;
  matchConfidence: number;
}

export interface DeliveryNote {
  id: number;
  supplierName: string | null;
  supplierTaxId: string | null;
  noteNumber: string | null;
  noteDate: string | null;
  status: 'DRAFT' | 'CONFIRMED';
  extractionProvider: string;
  sourceFilename: string | null;
  warnings: string[];
  createdAt: string;
  confirmedAt: string | null;
  confirmedBy: string | null;
  lines: DeliveryNoteLine[];
}

export type DeliveryNoteSummary = Pick<
  DeliveryNote,
  'id' | 'supplierName' | 'noteNumber' | 'noteDate' | 'status' | 'extractionProvider' | 'createdAt'
>;

export interface AiStatus {
  provider: string;
  readsImagesAndPdfs: boolean;
}

/** RFC 9457 problem details as produced by the API. */
export interface Problem {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  errors?: Record<string, string>;
}
