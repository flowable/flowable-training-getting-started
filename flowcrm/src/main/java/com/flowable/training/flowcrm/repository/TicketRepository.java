package com.flowable.training.flowcrm.repository;

import com.flowable.training.flowcrm.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
}
