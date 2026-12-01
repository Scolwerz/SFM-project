package hu.unideb.autoszerviz.model;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import hu.unideb.autoszerviz.entity.*;
import hu.unideb.autoszerviz.repository.*;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;

class DashboardServiceTest {
    AccessService access = mock(AccessService.class);
    TicketViewMapper ticketMapper = mock(TicketViewMapper.class);
    TicketRepository tickets = mock(TicketRepository.class);
    VehicleRepository vehicles = mock(VehicleRepository.class);
    DashboardService service = new DashboardService(access, ticketMapper, tickets, vehicles);
    HttpSession session = mock(HttpSession.class);

    private Ticket createTicket(Long id, TicketStatus status, User mechanic, LocalDateTime createdAt) {
        Ticket ticket = new Ticket();
        ticket.id = id;
        ticket.status = status;
        ticket.mechanic = mechanic;
        ticket.createdAt = createdAt;
        return ticket;
    }

    @Test
    void dashboardReturnsVehicleAndTicketSummaryForCustomer() {
        User customer = new User();
        customer.id = 1L;
        customer.role = Role.CUSTOMER;

        Ticket pending = createTicket(1L, TicketStatus.PENDING, null, LocalDateTime.of(2026, 11, 1, 10, 0));
        Ticket resolved = createTicket(2L, TicketStatus.RESOLVED, null, LocalDateTime.of(2026, 11, 2, 10, 0));
        Ticket cancelled = createTicket(3L, TicketStatus.CANCELLED, null, LocalDateTime.of(2026, 11, 3, 10, 0));

        when(access.currentUser(session)).thenReturn(customer);
        when(vehicles.countByOwnerIdAndActiveTrue(1L)).thenReturn(2L);
        when(tickets.findByCustomerIdOrderByStartAtDesc(1L)).thenReturn(List.of(pending, resolved, cancelled));
        when(ticketMapper.toView(any())).thenReturn(Map.of("ok", true));

        Map<String, Object> result = service.dashboard(session);

        assertEquals(2L, result.get("vehicles"));
        assertEquals(1L, result.get("active"));
        assertEquals(1L, result.get("closed"));
        assertEquals(3, ((List<?>) result.get("recent")).size());
    }

    @Test
    void dashboardReturnsAllTicketsSummaryForAdmin() {
        User admin = new User();
        admin.id = 2L;
        admin.role = Role.ADMIN;

        Ticket pending = createTicket(1L, TicketStatus.PENDING, null, LocalDateTime.now());
        Ticket accepted = createTicket(2L, TicketStatus.ACCEPTED, null, LocalDateTime.now());
        Ticket waiting = createTicket(3L, TicketStatus.AWAITING_CUSTOMER, null, LocalDateTime.now());
        Ticket resolved = createTicket(4L, TicketStatus.RESOLVED, null, LocalDateTime.now());

        when(access.currentUser(session)).thenReturn(admin);
        when(tickets.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(pending, accepted, waiting, resolved));
        when(ticketMapper.toView(pending)).thenReturn(Map.of("id", 1L));

        Map<String, Object> result = service.dashboard(session);

        verify(access).requireRole(admin, Role.MECHANIC, Role.ADMIN);
        assertEquals(1L, result.get("incoming"));
        assertEquals(1L, result.get("active"));
        assertEquals(1L, result.get("waiting"));
        assertEquals(1, ((List<?>) result.get("recent")).size());
    }

    @Test
    void dashboardFiltersTicketsToPendingAndOwnAssignedForMechanic() {
        User mechanic = new User();
        mechanic.id = 5L;
        mechanic.role = Role.MECHANIC;

        User otherMechanic = new User();
        otherMechanic.id = 6L;
        otherMechanic.role = Role.MECHANIC;

        Ticket pending = createTicket(1L, TicketStatus.PENDING, null, LocalDateTime.now());
        Ticket ownInProgress = createTicket(2L, TicketStatus.IN_PROGRESS, mechanic, LocalDateTime.now());
        Ticket ownWaiting = createTicket(3L, TicketStatus.AWAITING_CUSTOMER, mechanic, LocalDateTime.now());
        Ticket otherAssigned = createTicket(4L, TicketStatus.ACCEPTED, otherMechanic, LocalDateTime.now());
        Ticket unassignedClosed = createTicket(5L, TicketStatus.RESOLVED, null, LocalDateTime.now());

        when(access.currentUser(session)).thenReturn(mechanic);
        when(tickets.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(pending, ownInProgress, ownWaiting, otherAssigned, unassignedClosed));
        when(ticketMapper.toView(pending)).thenReturn(Map.of("id", 1L));

        Map<String, Object> result = service.dashboard(session);

        verify(access).requireRole(mechanic, Role.MECHANIC, Role.ADMIN);
        assertEquals(1L, result.get("incoming"));
        assertEquals(1L, result.get("active"));
        assertEquals(1L, result.get("waiting"));
        assertEquals(1, ((List<?>) result.get("recent")).size());
    }
}