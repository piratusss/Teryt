package pl.apiraszewski.app.teryt.infrastructure.cache;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Clears caches once the current transaction commits. Evicting earlier would let concurrent readers
 * refill the caches with data from before the commit.
 */
@Component
@RequiredArgsConstructor
public class AfterCommitCacheEvictor {

  private final CacheManager cacheManager;

  public void evict(String... cacheNames) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      clear(cacheNames);
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override
      public void afterCommit() {
        clear(cacheNames);
      }
    });
  }

  private void clear(String... cacheNames) {
    for (String cacheName : cacheNames) {
      Cache cache = cacheManager.getCache(cacheName);
      if (cache != null) {
        cache.clear();
      }
    }
  }
}
