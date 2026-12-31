package dev.imtiaz.paymentledger.type_rule;

import dev.imtiaz.paymentledger.transfer.TransferType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TypeRuleRepository extends JpaRepository<TypeRule, TransferType> {
}
