package za.ac.richfield.tmh.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.ac.richfield.tmh.dao.AuditLogDao;
import za.ac.richfield.tmh.dao.DriverDao;
import za.ac.richfield.tmh.dao.InvoiceDao;
import za.ac.richfield.tmh.dao.TripDao;
import za.ac.richfield.tmh.dto.InvoiceGenerateRequest;
import za.ac.richfield.tmh.exception.AccessDeniedException;
import za.ac.richfield.tmh.exception.ResourceNotFoundException;
import za.ac.richfield.tmh.exception.ScheduleConflictException;
import za.ac.richfield.tmh.model.Driver;
import za.ac.richfield.tmh.model.Invoice;
import za.ac.richfield.tmh.model.Trip;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class InvoiceService {
    private final InvoiceDao invoiceDao;
    private final TripDao tripDao;
    private final DriverDao driverDao;
    private final AuditLogDao auditLogDao;
    private final BigDecimal defaultRatePerKm;

    public InvoiceService(
            InvoiceDao invoiceDao,
            TripDao tripDao,
            DriverDao driverDao,
            AuditLogDao auditLogDao,
            @Value("${tmh.billing.default-rate-per-km:14.00}") BigDecimal defaultRatePerKm) {
        this.invoiceDao = invoiceDao;
        this.tripDao = tripDao;
        this.driverDao = driverDao;
        this.auditLogDao = auditLogDao;
        this.defaultRatePerKm = defaultRatePerKm;
    }

    public List<Invoice> listInvoices(CustomUserDetails user) {
        if ("ADMINISTRATOR".equals(user.getRole())) {
            return invoiceDao.findAll();
        }
        return invoiceDao.findByDriverId(user.getDriverId());
    }

    @Transactional
    public Invoice generateWeeklyInvoice(InvoiceGenerateRequest req, CustomUserDetails user) {
        if (!"ADMINISTRATOR".equals(user.getRole()) && !req.driverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("Drivers can only generate invoices for their own completed trips.");
        }
        if (req.periodEnd().isBefore(req.periodStart())) {
            throw new IllegalArgumentException("Billing period end date must be on or after start date.");
        }
        Driver driver = driverDao.findById(req.driverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + req.driverId()));

        List<Trip> eligibleTrips = tripDao.findUninvoicedCompletedTripsForUpdate(
                driver.getDriverId(), req.periodStart(), req.periodEnd());

        if (eligibleTrips.isEmpty()) {
            throw new IllegalArgumentException("No uninvoiced COMPLETED trips found in the selected date range.");
        }

        BigDecimal totalKm = eligibleTrips.stream()
                .map(Trip::getDistanceKm)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal rate = defaultRatePerKm.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = totalKm.multiply(rate).setScale(2, RoundingMode.HALF_UP);

        String invNum = String.format("TMH-%d-%s-%04d",
                driver.getDriverId(),
                req.periodEnd().format(DateTimeFormatter.BASIC_ISO_DATE),
                (int) (System.currentTimeMillis() % 10000));

        int invoiceId = invoiceDao.create(
                invNum, driver.getDriverId(), req.periodStart(), req.periodEnd(),
                eligibleTrips.size(), totalKm, rate, totalAmount);

        List<Integer> tripIds = eligibleTrips.stream().map(Trip::getTripId).toList();
        tripDao.linkTripsToInvoice(tripIds, invoiceId);

        auditLogDao.insert(user.getUserId(), "INVOICE_GENERATED", "invoices", invoiceId,
                "Generated invoice " + invNum + " (" + eligibleTrips.size() + " trips, R " + totalAmount + ")");
        return invoiceDao.findById(invoiceId).orElseThrow();
    }

    @Transactional
    public Invoice markInvoicePaid(int invoiceId, CustomUserDetails user) {
        if (!"ADMINISTRATOR".equals(user.getRole())) {
            throw new AccessDeniedException("Only administrators can mark invoices as PAID.");
        }
        Invoice inv = invoiceDao.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        if (!"ISSUED".equals(inv.getStatus())) {
            throw new IllegalArgumentException("Only ISSUED invoices can be marked as PAID.");
        }
        invoiceDao.markPaid(invoiceId);
        auditLogDao.insert(user.getUserId(), "INVOICE_PAID", "invoices", invoiceId,
                "Marked invoice " + inv.getInvoiceNumber() + " as PAID");
        return invoiceDao.findById(invoiceId).orElseThrow();
    }

    @Transactional
    public Invoice cancelInvoice(int invoiceId, String reason, CustomUserDetails user) {
        Invoice inv = invoiceDao.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !inv.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("You do not have permission to cancel this invoice.");
        }
        if ("PAID".equals(inv.getStatus())) {
            throw new ScheduleConflictException("Paid invoices are immutable and cannot be cancelled.");
        }
        if ("CANCELLED".equals(inv.getStatus())) {
            throw new IllegalArgumentException("Invoice is already cancelled.");
        }
        invoiceDao.cancel(invoiceId, reason.trim());
        tripDao.unlinkTripsFromInvoice(invoiceId);
        auditLogDao.insert(user.getUserId(), "INVOICE_CANCELLED", "invoices", invoiceId,
                "Cancelled invoice " + inv.getInvoiceNumber() + ": " + reason.trim());
        return invoiceDao.findById(invoiceId).orElseThrow();
    }

    public byte[] generatePdf(int invoiceId, CustomUserDetails user) {
        Invoice inv = invoiceDao.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !inv.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("Access denied to invoice PDF.");
        }
        List<Trip> trips = tripDao.findByInvoiceId(invoiceId);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 40, 40);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(3, 105, 161));
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, Color.DARK_GRAY);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, Color.BLACK);

            Paragraph title = new Paragraph("OUTSURANCE TAKE-ME-HOME TRACKING SYSTEM", titleFont);
            title.setAlignment(Element.ALIGN_LEFT);
            doc.add(title);

            Paragraph subtitle = new Paragraph("DRIVER WEEKLY TAX INVOICE", subFont);
            subtitle.setSpacingAfter(12);
            doc.add(subtitle);

            PdfPTable meta = new PdfPTable(2);
            meta.setWidthPercentage(100);
            meta.setSpacingAfter(14);
            addMetaCell(meta, "Invoice Number: " + inv.getInvoiceNumber(), boldFont);
            addMetaCell(meta, "Invoice Status: " + inv.getStatus(), boldFont);
            addMetaCell(meta, "Billing Period: " + inv.getPeriodStart() + " to " + inv.getPeriodEnd(), bodyFont);
            addMetaCell(meta, "Issue Date: " + inv.getIssuedAt().toLocalDate(), bodyFont);
            addMetaCell(meta, "Driver Name: " + inv.getDriverName() + " (ID: " + inv.getDriverId() + ")", bodyFont);
            addMetaCell(meta, "Contact Email: " + inv.getDriverEmail(), bodyFont);
            addMetaCell(meta, "Client Entity: OUTsurance Take-Me-Home", bodyFont);
            addMetaCell(meta, "Stored Rate: R " + inv.getRatePerKm() + " / km", boldFont);
            doc.add(meta);

            PdfPTable table = new PdfPTable(new float[]{1.1f, 1.6f, 4.3f, 1.4f, 1.4f});
            table.setWidthPercentage(100);
            table.setSpacingAfter(12);
            String[] headers = {"Trip ID", "Date", "Route (Pickup -> Destination)", "Dist (km)", "Method"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, boldFont));
                cell.setBackgroundColor(new Color(226, 232, 240));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (Trip t : trips) {
                table.addCell(cell(String.valueOf(t.getTripId()), bodyFont));
                table.addCell(cell(t.getStartTime().toLocalDate().toString(), bodyFont));
                String route = t.getPickupAddress() + " -> " + t.getDestinationAddress();
                if ("MANUAL".equalsIgnoreCase(t.getTrackingMethod()) && t.getCorrectionReason() != null) {
                    route += "\n[Manual Note: " + t.getCorrectionReason() + "]";
                }
                table.addCell(cell(route, bodyFont));
                table.addCell(cell(t.getDistanceKm().toPlainString(), bodyFont));
                table.addCell(cell(t.getTrackingMethod(), bodyFont));
            }
            doc.add(table);

            Paragraph totals = new Paragraph(
                    "Total Completed Trips: " + inv.getTotalTrips() + "\n" +
                    "Total Billable Distance: " + inv.getTotalDistanceKm() + " km\n" +
                    "Applied Rate per km: R " + inv.getRatePerKm() + "\n\n" +
                    "TOTAL AMOUNT DUE: R " + inv.getTotalAmountZar(),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(15, 23, 42)));
            totals.setSpacingBefore(6);
            totals.setSpacingAfter(16);
            doc.add(totals);

            Paragraph footer = new Paragraph(
                    "Generated by OpenPDF | Verified via Insurance Take-Me-Home Tracking System (Group 4 - Richfield)",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8.5f, Color.GRAY));
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to render OpenPDF invoice document.", e);
        }
    }

    private void addMetaCell(PdfPTable table, String text, Font font) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setBorderColor(new Color(203, 213, 225));
        c.setPadding(5);
        table.addCell(c);
    }

    private PdfPCell cell(String text, Font font) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setPadding(5);
        return c;
    }
}
