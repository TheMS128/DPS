package com.project.repositories;

import com.project.models.AccessToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

/**
 * Токены мобильного приложения.
 */
public interface AccessTokenRepository extends JpaRepository<AccessToken, String> {

    @Query("select t from AccessToken t join fetch t.user where t.tokenHash = :hash and t.expiresAt > :now")
    Optional<AccessToken> findActive(@Param("hash") String hash, @Param("now") Instant now);

    /**
     * Продлевает токен запросом, а не через сущность: если его уже отозвали, ничего не произойдёт.
     */
    @Modifying
    @Query("update AccessToken t set t.expiresAt = :expiresAt where t.tokenHash = :hash")
    void extend(@Param("hash") String hash, @Param("expiresAt") Instant expiresAt);

    /**
     * Сначала записывает изменения пользователя и тем занимает его строку. Вход со старым паролем, начатый в это же время,
     * либо уже закончен и его токен удалится здесь, либо дождётся и увидит новый пароль.
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from AccessToken t where t.user.id = :userId")
    void deleteByUser(@Param("userId") String userId);

    @Modifying
    @Query("delete from AccessToken t where t.tokenHash = :hash")
    void deleteByHash(@Param("hash") String hash);

    @Modifying
    @Query("delete from AccessToken t where t.expiresAt <= :now")
    int deleteExpired(@Param("now") Instant now);
}
