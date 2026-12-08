package za.ac.richfield.tmh.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import za.ac.richfield.tmh.dto.InvoiceCancelRequest;
import za.ac.richfield.tmh.dto.InvoiceGenerateRequest;
import za.ac.richfield.tmh.model.Invoice;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.InvoiceService;

import java.util.List;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {
    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public List<Invoice> list(@AuthenticationPrincipal CustomUserDetails user) {
        return invoiceService.listInvoices(user);
    }

    @PostMapping("/generate")
    public Invoice generate(@Valid @RequestBody InvoiceGenerateRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return invoiceService.generateWeeklyInvoice(req, user);
    }

    @PostMapping("/{invoiceId}/pay")
    public Invoice markPaid(@PathVariable int invoiceId, @AuthenticationPrincipal CustomUserDetails user) {
        return invoiceService.markInvoicePaid(invoiceId, user);
    }

    @PostMapping("/{invoiceId}/cancel")
    public Invoice cancel(@PathVariable int invoiceId, @Valid @RequestBody InvoiceCancelRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return invoiceService.cancelInvoice(invoiceId, req.reason(), user);
    }

    @GetMapping("/{invoiceId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable int invoiceId, @AuthenticationPrincipal CustomUserDetails user) {
        byte[] pdfBytes = invoiceService.generatePdf(invoiceId, user);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=TMH-Invoice-" + invoiceId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
}
