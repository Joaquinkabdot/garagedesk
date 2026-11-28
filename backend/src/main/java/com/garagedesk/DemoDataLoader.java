package com.garagedesk;

import com.garagedesk.appointment.Appointment;
import com.garagedesk.appointment.AppointmentRepository;
import com.garagedesk.appointment.AppointmentStatus;
import com.garagedesk.appointment.ServiceType;
import com.garagedesk.auth.AppUser;
import com.garagedesk.auth.AppUserRepository;
import com.garagedesk.auth.Role;
import com.garagedesk.common.WorkshopProperties;
import com.garagedesk.customer.Customer;
import com.garagedesk.customer.CustomerRepository;
import com.garagedesk.customer.Vehicle;
import com.garagedesk.inventory.Part;
import com.garagedesk.inventory.PartRepository;
import com.garagedesk.invoice.InvoiceDtos.IssueInvoiceRequest;
import com.garagedesk.invoice.InvoiceDtos.LabourLine;
import com.garagedesk.invoice.InvoiceDtos.PartLine;
import com.garagedesk.invoice.InvoiceService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds a believable workshop for local runs and screenshots ({@code GARAGEDESK_DEMO_DATA=true}).
 * Demo users all share the password {@code garagedesk}; never enable this outside a demo.
 */
@Component
@ConditionalOnProperty(name = "garagedesk.demo-data", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    static final String DEMO_PASSWORD = "garagedesk";

    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final PartRepository parts;
    private final AppointmentRepository appointments;
    private final InvoiceService invoices;
    private final PasswordEncoder passwordEncoder;
    private final WorkshopProperties workshop;
    private final Clock clock;

    public DemoDataLoader(AppUserRepository users, CustomerRepository customers, PartRepository parts,
                          AppointmentRepository appointments, InvoiceService invoices,
                          PasswordEncoder passwordEncoder, WorkshopProperties workshop, Clock clock) {
        this.users = users;
        this.customers = customers;
        this.parts = parts;
        this.appointments = appointments;
        this.invoices = invoices;
        this.passwordEncoder = passwordEncoder;
        this.workshop = workshop;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        users.saveAll(List.of(
                new AppUser("admin@garagedesk.dev", hash, "Lucía Romero", Role.ADMIN),
                new AppUser("recepcion@garagedesk.dev", hash, "Marta Sánchez", Role.RECEPTION),
                new AppUser("mecanico@garagedesk.dev", hash, "Javier Ortega", Role.MECHANIC)));

        List<Part> catalogue = parts.saveAll(List.of(
                part("W712/75", "Filtro de aceite Mann W712/75", "5.90", "11.50", "12", "4"),
                part("BOSCH-BP1023", "Pastillas de freno delanteras Bosch", "27.40", "54.00", "6", "2"),
                part("OIL-5W30-5L", "Aceite Castrol Edge 5W30 C3 5L", "39.90", "64.00", "8", "3"),
                part("BAT-E39", "Batería Varta Blue Dynamic E39 70Ah", "92.00", "139.00", "1", "2"),
                part("AIR-C2433", "Filtro de aire Mann C 24 033", "9.80", "19.90", "5", "2"),
                part("NGK-BKR6E", "Bujía NGK BKR6E", "3.10", "7.50", "20", "8"),
                part("TYR-20555R16", "Neumático Michelin Primacy 4 205/55 R16", "71.00", "98.00", "4", "4")));

        Customer ana = customer("Ana García López", "+34 612 345 678", "ana.garcia@example.com", "12345678Z");
        Vehicle ibiza = ana.addVehicle("1234LMN", "SEAT", "Ibiza", 2019, null);
        Customer pedro = customer("Pedro Martín Ruiz", "+34 699 111 222", null, "23456789D");
        Vehicle golf = pedro.addVehicle("5678KJH", "Volkswagen", "Golf", 2016, null);
        Customer transportes = customer("Transportes Calatrava S.L.", "+34 926 123 456", "flota@example.com",
                "B13999999");
        Vehicle transit = transportes.addVehicle("9012MPT", "Ford", "Transit Custom", 2021, null);
        Vehicle berlingo = transportes.addVehicle("3456LBC", "Citroën", "Berlingo", 2018, null);
        customers.saveAll(List.of(ana, pedro, transportes));

        LocalDate today = LocalDate.now(clock.withZone(workshop.zone()));
        LocalDate workday = isWorkday(today) ? today : nextWorkday(today);
        LocalDate lastWorkday = previousWorkday(today);

        Appointment done = appointment(golf, lastWorkday, "09:00", "11:00", ServiceType.OIL_SERVICE,
                "Revisión de 120.000 km");
        done.moveTo(AppointmentStatus.IN_PROGRESS);
        done.moveTo(AppointmentStatus.COMPLETED);
        appointments.save(done);
        Appointment inProgress = appointment(transit, workday, "08:30", "12:00", ServiceType.BRAKES,
                "Ruido al frenar, revisar discos");
        inProgress.moveTo(AppointmentStatus.IN_PROGRESS);
        appointments.saveAll(List.of(inProgress,
                appointment(ibiza, workday, "10:00", "11:00", ServiceType.PRE_ITV_CHECK, "ITV el próximo martes"),
                appointment(berlingo, workday, "12:00", "14:30", ServiceType.DIAGNOSTICS, "Testigo motor encendido"),
                appointment(ibiza, nextWorkday(workday), "16:00", "17:00", ServiceType.TYRES, "Cambiar 2 delanteros")));

        invoices.issue(new IssueInvoiceRequest(done.getId(),
                List.of(new LabourLine("Mano de obra revisión", new BigDecimal("1.5"), new BigDecimal("48.00"))),
                List.of(new PartLine(catalogue.get(0).getId(), BigDecimal.ONE),
                        new PartLine(catalogue.get(2).getId(), BigDecimal.ONE))));
        log.info("Demo data loaded: log in as admin@garagedesk.dev / {}", DEMO_PASSWORD);
    }

    private Appointment appointment(Vehicle v, LocalDate day, String from, String to, ServiceType type,
                                    String notes) {
        return new Appointment(v, at(day, from), at(day, to), type, notes);
    }

    private Instant at(LocalDate day, String time) {
        return day.atTime(LocalTime.parse(time)).atZone(workshop.zone()).toInstant();
    }

    private static boolean isWorkday(LocalDate d) {
        return d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    private static LocalDate nextWorkday(LocalDate d) {
        LocalDate next = d.plusDays(1);
        while (!isWorkday(next)) {
            next = next.plusDays(1);
        }
        return next;
    }

    private static LocalDate previousWorkday(LocalDate d) {
        LocalDate prev = d.minusDays(1);
        while (!isWorkday(prev)) {
            prev = prev.minusDays(1);
        }
        return prev;
    }

    private static Customer customer(String name, String phone, String email, String taxId) {
        return new Customer(name, phone, email, taxId);
    }

    private static Part part(String sku, String name, String cost, String price, String stock, String min) {
        Part p = new Part(sku, name, new BigDecimal(cost), new BigDecimal(price), new BigDecimal(min));
        p.receive(new BigDecimal(stock), new BigDecimal(cost));
        return p;
    }
}
