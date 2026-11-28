package com.garagedesk.invoice;

import com.garagedesk.appointment.Appointment;
import com.garagedesk.appointment.AppointmentService;
import com.garagedesk.appointment.AppointmentStatus;
import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.common.PageResponse;
import com.garagedesk.common.WorkshopProperties;
import com.garagedesk.inventory.Part;
import com.garagedesk.inventory.PartRepository;
import com.garagedesk.invoice.InvoiceDtos.InvoiceSummary;
import com.garagedesk.invoice.InvoiceDtos.InvoiceView;
import com.garagedesk.invoice.InvoiceDtos.IssueInvoiceRequest;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InvoiceService {

    private final InvoiceRepository invoices;
    private final AppointmentService appointments;
    private final PartRepository parts;
    private final InvoiceNumberGenerator numbers;
    private final WorkshopProperties workshop;
    private final Clock clock;

    public InvoiceService(InvoiceRepository invoices, AppointmentService appointments, PartRepository parts,
                          InvoiceNumberGenerator numbers, WorkshopProperties workshop, Clock clock) {
        this.invoices = invoices;
        this.appointments = appointments;
        this.parts = parts;
        this.numbers = numbers;
        this.workshop = workshop;
        this.clock = clock;
    }

    /**
     * Issues the invoice for a completed job: prices the labour and parts, takes the parts out of
     * stock and assigns the next correlative number - all in one transaction.
     */
    public InvoiceView issue(IssueInvoiceRequest request) {
        Appointment appointment = appointments.find(request.appointmentId());
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BusinessRuleException("appointment-not-completed",
                    "Only completed appointments can be invoiced (status is " + appointment.getStatus() + ")");
        }
        if (invoices.existsByAppointmentId(appointment.getId())) {
            throw new BusinessRuleException("already-invoiced",
                    "Appointment " + appointment.getId() + " already has an invoice");
        }

        LocalDate today = LocalDate.now(clock.withZone(workshop.zone()));
        Invoice invoice = new Invoice(numbers.next(today.getYear()), appointment,
                appointment.getVehicle().getOwner(), today, workshop.vatRate());
        request.labourLines().forEach(l -> invoice.addLabour(l.description(), l.hours(), l.hourlyRate()));
        request.partLines().forEach(l -> {
            Part part = parts.findById(l.partId()).orElseThrow(() -> new NotFoundException("Part", l.partId()));
            part.consume(l.quantity());
            invoice.addPart(part, l.quantity());
        });
        invoice.computeTotals();
        return InvoiceView.of(invoices.save(invoice));
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceSummary> list(Pageable pageable) {
        return PageResponse.of(invoices.findAllBy(pageable), InvoiceSummary::of);
    }

    @Transactional(readOnly = true)
    public InvoiceView get(long id) {
        return InvoiceView.of(find(id));
    }

    public InvoiceView markPaid(long id) {
        Invoice invoice = find(id);
        invoice.markPaid(clock.instant());
        return InvoiceView.of(invoice);
    }

    private Invoice find(long id) {
        return invoices.findWithLinesById(id).orElseThrow(() -> new NotFoundException("Invoice", id));
    }
}
