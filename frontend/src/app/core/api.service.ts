import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AiStatus,
  Appointment,
  AppointmentStatus,
  Customer,
  Dashboard,
  DeliveryNote,
  DeliveryNoteSummary,
  Invoice,
  InvoiceSummary,
  IssueInvoiceRequest,
  Page,
  Part,
  ServiceType,
  Vehicle,
} from './models';

/** Thin typed client over the REST API. All paths are relative: dev proxy and nginx route /api. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>('/api/dashboard');
  }

  // Customers & vehicles
  searchCustomers(q: string, page = 0): Observable<Page<Customer>> {
    return this.http.get<Page<Customer>>('/api/customers', { params: new HttpParams().set('q', q).set('page', page) });
  }

  createCustomer(body: { fullName: string; phone: string; email?: string | null; taxId?: string | null }): Observable<Customer> {
    return this.http.post<Customer>('/api/customers', body);
  }

  addVehicle(customerId: number, body: { plate: string; make: string; model: string; modelYear?: number | null }): Observable<Vehicle> {
    return this.http.post<Vehicle>(`/api/customers/${customerId}/vehicles`, body);
  }

  // Appointments
  appointments(from: string, to: string): Observable<Appointment[]> {
    return this.http.get<Appointment[]>('/api/appointments', { params: { from, to } });
  }

  bookAppointment(body: {
    vehicleId: number;
    startsAt: string;
    endsAt: string;
    serviceType: ServiceType;
    notes?: string;
  }): Observable<Appointment> {
    return this.http.post<Appointment>('/api/appointments', body);
  }

  changeStatus(id: number, status: AppointmentStatus): Observable<Appointment> {
    return this.http.patch<Appointment>(`/api/appointments/${id}/status`, { status });
  }

  // Inventory
  parts(q = ''): Observable<Page<Part>> {
    return this.http.get<Page<Part>>('/api/parts', { params: { q, size: 200 } });
  }

  // Invoices
  invoices(page = 0): Observable<Page<InvoiceSummary>> {
    return this.http.get<Page<InvoiceSummary>>('/api/invoices', { params: { page } });
  }

  invoice(id: number): Observable<Invoice> {
    return this.http.get<Invoice>(`/api/invoices/${id}`);
  }

  issueInvoice(body: IssueInvoiceRequest): Observable<Invoice> {
    return this.http.post<Invoice>('/api/invoices', body);
  }

  markPaid(id: number): Observable<Invoice> {
    return this.http.post<Invoice>(`/api/invoices/${id}/payment`, {});
  }

  // Delivery notes
  aiStatus(): Observable<AiStatus> {
    return this.http.get<AiStatus>('/api/delivery-notes/ai-status');
  }

  deliveryNotes(): Observable<Page<DeliveryNoteSummary>> {
    return this.http.get<Page<DeliveryNoteSummary>>('/api/delivery-notes');
  }

  deliveryNote(id: number): Observable<DeliveryNote> {
    return this.http.get<DeliveryNote>(`/api/delivery-notes/${id}`);
  }

  uploadDeliveryNote(file: File): Observable<DeliveryNote> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<DeliveryNote>('/api/delivery-notes', form);
  }

  submitDeliveryNoteText(text: string): Observable<DeliveryNote> {
    return this.http.post<DeliveryNote>('/api/delivery-notes/text', { text });
  }

  assignLine(noteId: number, lineId: number, partId: number | null): Observable<DeliveryNote> {
    return this.http.put<DeliveryNote>(`/api/delivery-notes/${noteId}/lines/${lineId}`, { partId });
  }

  confirmDeliveryNote(id: number): Observable<DeliveryNote> {
    return this.http.post<DeliveryNote>(`/api/delivery-notes/${id}/confirm`, {});
  }

  discardDeliveryNote(id: number): Observable<void> {
    return this.http.delete<void>(`/api/delivery-notes/${id}`);
  }
}
