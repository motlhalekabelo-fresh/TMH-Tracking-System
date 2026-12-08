package za.ac.richfield.tmh;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import za.ac.richfield.tmh.dao.*;
import za.ac.richfield.tmh.dto.*;
import za.ac.richfield.tmh.exception.AuthenticationFailedException;
import za.ac.richfield.tmh.exception.ScheduleConflictException;
import za.ac.richfield.tmh.model.*;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.security.JwtUtil;
import za.ac.richfield.tmh.service.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TmhUnitTests {
    private UserDao userDao;
    private DriverDao driverDao;
    private DispatchDao dispatchDao;
    private TripDao tripDao;
    private InvoiceDao invoiceDao;
    private AuditLogDao auditLogDao;
    private ReminderDao reminderDao;
    private PasswordEncoder encoder;
    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        userDao = mock(UserDao.class);
        driverDao = mock(DriverDao.class);
        dispatchDao = mock(DispatchDao.class);
        tripDao = mock(TripDao.class);
        invoiceDao = mock(InvoiceDao.class);
        auditLogDao = mock(AuditLogDao.class);
        reminderDao = mock(ReminderDao.class);
        encoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil("RichfieldGroup4TMHTrackingSystemSecretKey2026ProductionGrade!", 3600000);
    }

    @Test
    void ut01_activeDriverLoginIssuesJwt() {
        User u = new User();
        u.setUserId(2);
        u.setDriverId(104);
        u.setUsername("kabelo");
        u.setPasswordHash(encoder.encode("Driver@1234"));
        u.setRole("DRIVER");

        Driver d = new Driver();
        d.setDriverId(104);
        d.setFirstName("Kabelo");
        d.setLastName("Motlhale");
        d.setAccountStatus("ACTIVE");

        when(userDao.findByUsername("kabelo")).thenReturn(Optional.of(u));
        when(driverDao.findById(104)).thenReturn(Optional.of(d));

        AuthService authService = new AuthService(userDao, driverDao, encoder, jwtUtil);
        LoginResponse resp = authService.login(new LoginRequest("kabelo", "Driver@1234"));

        assertNotNull(resp.token());
        assertEquals("DRIVER", resp.role());
        assertEquals(104, resp.driverId());
    }

    @Test
    void ut02_deactivatedDriverLoginRejected() {
        User u = new User();
        u.setUserId(5);
        u.setDriverId(107);
        u.setUsername("siphiwe");
        u.setPasswordHash(encoder.encode("Driver@1234"));
        u.setRole("DRIVER");

        Driver d = new Driver();
        d.setDriverId(107);
        d.setAccountStatus("DEACTIVATED");

        when(userDao.findByUsername("siphiwe")).thenReturn(Optional.of(u));
        when(driverDao.findById(107)).thenReturn(Optional.of(d));

        AuthService authService = new AuthService(userDao, driverDao, encoder, jwtUtil);
        assertThrows(AuthenticationFailedException.class,
                () -> authService.login(new LoginRequest("siphiwe", "Driver@1234")));
    }

    @Test
    void ut03_overlappingDispatchThrowsConflict() {
        Driver d = new Driver();
        d.setDriverId(104);
        d.setAccountStatus("ACTIVE");
        when(driverDao.findById(104)).thenReturn(Optional.of(d));
        when(dispatchDao.checkOverlap(eq(104), any(), any(), isNull())).thenReturn(true);

        DispatchService service = new DispatchService(dispatchDao, driverDao, reminderDao, auditLogDao);
        CustomUserDetails kabelo = new CustomUserDetails(2, 104, "kabelo", "DRIVER");
        DispatchCreateRequest req = new DispatchCreateRequest(
                104, "Test Client", "0820000000", "Sandton", "Soweto",
                LocalDateTime.now().plusHours(1), LocalDateTime.now().plusHours(2), null);

        assertThrows(ScheduleConflictException.class, () -> service.createDispatch(req, kabelo));
        verify(dispatchDao, never()).create(anyInt(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void ut04_gpsAccuracyAbove20MetersRejected() {
        Trip t = new Trip();
        t.setTripId(500);
        t.setDriverId(104);
        t.setStatus("IN_PROGRESS");
        t.setDistanceKm(BigDecimal.ZERO);
        when(tripDao.findById(500)).thenReturn(Optional.of(t));

        TripService tripService = new TripService(tripDao, dispatchDao, auditLogDao);
        CustomUserDetails kabelo = new CustomUserDetails(2, 104, "kabelo", "DRIVER");

        assertThrows(IllegalArgumentException.class,
                () -> tripService.recordGpsPoint(500, new GpsPointRequest(-26.20, 28.04, 25.5), kabelo));
    }

    @Test
    void ut05_blankManualCorrectionReasonRejected() {
        Trip t = new Trip();
        t.setTripId(500);
        t.setDriverId(104);
        t.setStatus("COMPLETED");
        when(tripDao.findById(500)).thenReturn(Optional.of(t));

        TripService tripService = new TripService(tripDao, dispatchDao, auditLogDao);
        CustomUserDetails kabelo = new CustomUserDetails(2, 104, "kabelo", "DRIVER");

        assertThrows(IllegalArgumentException.class,
                () -> tripService.flagManualCorrection(500, new ManualCorrectionRequest(new BigDecimal("14.00"), "   "), kabelo));
    }

    @Test
    void ut06_generateWeeklyInvoiceCalculatesTotalAndLinksTrips() {
        Driver d = new Driver();
        d.setDriverId(104);
        d.setFirstName("Kabelo");
        d.setLastName("Motlhale");
        d.setEmail("k.motlhale@tmh-fleet.co.za");
        when(driverDao.findById(104)).thenReturn(Optional.of(d));

        Trip t1 = new Trip();
        t1.setTripId(412);
        t1.setDistanceKm(new BigDecimal("16.40"));
        Trip t2 = new Trip();
        t2.setTripId(418);
        t2.setDistanceKm(new BigDecimal("8.14"));
        when(tripDao.findUninvoicedCompletedTripsForUpdate(eq(104), any(), any())).thenReturn(List.of(t1, t2));

        Invoice saved = new Invoice();
        saved.setInvoiceId(1);
        saved.setInvoiceNumber("TMH-104-20261208-0001");
        saved.setTotalAmountZar(new BigDecimal("343.56"));
        when(invoiceDao.create(anyString(), eq(104), any(), any(), eq(2), eq(new BigDecimal("24.54")), eq(new BigDecimal("14.00")), eq(new BigDecimal("343.56"))))
                .thenReturn(1);
        when(invoiceDao.findById(1)).thenReturn(Optional.of(saved));

        InvoiceService invoiceService = new InvoiceService(invoiceDao, tripDao, driverDao, auditLogDao, new BigDecimal("14.00"));
        CustomUserDetails kabelo = new CustomUserDetails(2, 104, "kabelo", "DRIVER");

        Invoice result = invoiceService.generateWeeklyInvoice(
                new InvoiceGenerateRequest(104, LocalDate.now().minusDays(7), LocalDate.now()), kabelo);

        assertEquals(new BigDecimal("343.56"), result.getTotalAmountZar());
        verify(tripDao).linkTripsToInvoice(List.of(412, 418), 1);
    }

    @Test
    void ut07_cancelPaidInvoiceRejected() {
        Invoice paid = new Invoice();
        paid.setInvoiceId(9);
        paid.setDriverId(104);
        paid.setStatus("PAID");
        when(invoiceDao.findById(9)).thenReturn(Optional.of(paid));

        InvoiceService invoiceService = new InvoiceService(invoiceDao, tripDao, driverDao, auditLogDao, new BigDecimal("14.00"));
        CustomUserDetails admin = new CustomUserDetails(1, null, "admin", "ADMINISTRATOR");

        assertThrows(ScheduleConflictException.class,
                () -> invoiceService.cancelInvoice(9, "Attempt to cancel paid invoice", admin));
    }
}
