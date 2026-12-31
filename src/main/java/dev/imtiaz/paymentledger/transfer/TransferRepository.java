package dev.imtiaz.paymentledger.transfer;

import dev.imtiaz.paymentledger.account.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository extends JpaRepository<Transfer, Long> {
    List<Transfer> findByTransferStatus(TransferStatus transferStatus);
    Optional<Transfer> findByIdempotencyKey(UUID idempotencyKey);

    @Query("""
        select t 
        from Transfer t 
        where (t.senderAccount = :firstAccount and t.receiverAccount = :secondAccount) or (t.senderAccount = :secondAccount and t.receiverAccount = :firstAccount) 
        order by t.transferTime desc""")
    List<Transfer> findTransfersBetween(Account firstAccount, Account secondAccount);
}
