package com.tongtheanh.simplebank.entry;

import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.common.PageResponse;
import com.tongtheanh.simplebank.entry.dto.EntryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class EntryService {

    private final AccountRepository accountRepository;
    private final EntryRepository entryRepository;

    @Transactional(readOnly = true)
    public PageResponse<EntryResponse> getMyEntries(Long userId, int page, int size) {
        Long accountId = accountRepository.findIdByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Account not found"));

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));

        return PageResponse.from(
                entryRepository.findByAccountId(accountId, pageable).map(EntryResponse::from));
    }
}
