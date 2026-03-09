package com.adventnet.sym.adsm.common.server.util;

import com.zoho.toolkit.cache.Cache;
import com.zoho.toolkit.cache.CacheOptions;
import java.net.InetAddress;
import java.time.Duration;

public class DNSIPCache {
   private static DNSIPCache handler = null;
   private static final int DEFAULT_EXPIRY_TIME = 30;
   CacheOptions<String, String> cacheOptions = CacheOptions.builder().initialCapacity(250).maximumSize(3000L).expireAfter(Duration.ofSeconds(30L)).build();
   Cache<String, String> cache = Cache.createCache("DNSIPCache", this.cacheOptions);

   private DNSIPCache() {
   }

   public static DNSIPCache getInstance() {
      if (handler == null) {
         synchronized (DNSIPCache.class) {
            handler = new DNSIPCache();
         }
      }

      return handler;
   }

   public String getIP(String dns) {
      if (this.cache.get(dns) != null) {
         return (String)this.cache.get(dns);
      } else {
         DNSIPCache.GetIP ip = new DNSIPCache.GetIP(dns);
         ip.start();
         long t = System.currentTimeMillis();

         try {
            while (this.cache.get(dns) == null) {
               Thread.sleep(5L);
               if (System.currentTimeMillis() - t > 1000L) {
                  this.cache.put(dns, "-");
                  ip.stop();
                  break;
               }
            }
         } catch (Exception var6) {
            var6.printStackTrace();
         }

         return (String)this.cache.get(dns);
      }
   }

   public String getIPFromCache(String machineName) {
      return (String)this.cache.get(machineName);
   }

   class GetIP extends Thread {
      public String ip = null;
      public String dns = null;

      public GetIP() {
      }

      public GetIP(String dns) {
         this.dns = dns;
      }

      @Override
      public void run() {
         try {
            InetAddress inet = InetAddress.getByName(this.dns);
            this.ip = inet.getHostAddress();
            DNSIPCache.this.cache.put(this.dns, this.ip);
         } catch (Exception var2) {
            DNSIPCache.this.cache.put(this.dns, "-");
         }
      }
   }
}
