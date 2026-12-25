package com.tongtheanh.simplebank.entry;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntryRepository extends JpaRepository<Entry, Long> {

    @EntityGraph(attributePaths = {"transfer.fromAccount.user", "transfer.toAccount.user"})
    Page<Entry> findByAccountId(Long accountId, Pageable pageable);
}
