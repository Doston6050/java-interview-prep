package uz.javaprep.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.javaprep.ai.AiProperties;
import uz.javaprep.dto.AiQuotaDto;
import uz.javaprep.entity.AiUsage;
import uz.javaprep.exception.ApiException;
import uz.javaprep.repository.AiUsageRepository;
import uz.javaprep.security.AuthUser;

import java.time.Clock;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class AiQuotaService {

    private final AiUsageRepository repository;
    private final AiProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AiQuotaDto quota(AuthUser user) {
        int used = used(user);
        int limit = properties.dailyLimit();
        return new AiQuotaDto(limit, used, Math.max(0, limit - used), user.isAdmin());
    }

    @Transactional(readOnly = true)
    public void ensureAvailable(AuthUser user) {
        if (!user.isAdmin() && used(user) >= properties.dailyLimit()) {
            throw ApiException.tooManyRequests("Bugungi AI limiti tugadi (" + properties.dailyLimit() + " ta so'rov). Ertaga davom eting");
        }
    }

    @Transactional
    public void record(AuthUser user) {
        repository.increment(user.id(), today());
    }

    private int used(AuthUser user) {
        return repository.findByUserIdAndUsageDate(user.id(), today()).map(AiUsage::getRequestCount).orElse(0);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
