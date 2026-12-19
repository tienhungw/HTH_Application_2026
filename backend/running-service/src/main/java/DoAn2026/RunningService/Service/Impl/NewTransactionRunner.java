package DoAn2026.RunningService.Service.Impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Chạy một việc trong transaction MỚI (REQUIRES_NEW). Cần khi gọi từ callback sau commit: lúc đó Spring vẫn coi
 * transaction vừa commit là đang tồn tại, REQUIRED sẽ nhập vào nó (ghi không được commit, việc "sau commit" lồng
 * bên trong không bao giờ chạy).
 */
@Component
class NewTransactionRunner {

    private final TransactionTemplate template;

    // Hai constructor: phải chỉ rõ cho Spring, nếu không Spring dùng constructor không tham số (template = null)
    @Autowired
    public NewTransactionRunner(PlatformTransactionManager transactionManager) {
        this.template = new TransactionTemplate(transactionManager);
        this.template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // Cho test: chạy thẳng không cần transaction manager
    protected NewTransactionRunner() {
        this.template = null;
    }

    public void run(Runnable action) {
        template.executeWithoutResult(status -> action.run());
    }
}
