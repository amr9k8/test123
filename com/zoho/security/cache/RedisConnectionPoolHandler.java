package com.zoho.security.cache;

import com.adventnet.iam.security.SecurityFilterProperties;
import com.zoho.instrument.redis.RedisConnectionCall;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisSentinelPool;
import redis.clients.jedis.exceptions.JedisException;

public class RedisConnectionPoolHandler {
   private static Map<CacheConfiguration, JedisPool> cacheConfigVsJedisPool = null;
   private static Map<CacheConfiguration, JedisSentinelPool> cacheConfigVsJedisSentinelPool = null;
   public static final String TLS_V_1_2 = "TLSv1.2";
   private static SSLSocketFactory sslSocketFactory = null;
   private static SSLParameters sslParameters = null;
   private static TrustManager[] trustAllCerts = new TrustManager[]{new X509TrustManager() {
      @Override
      public void checkClientTrusted(X509Certificate[] x509Certificates, String s) throws CertificateException {
      }

      @Override
      public void checkServerTrusted(X509Certificate[] x509Certificates, String s) throws CertificateException {
      }

      @Override
      public X509Certificate[] getAcceptedIssuers() {
         return new X509Certificate[0];
      }
   }};

   private static void createJedisPoolIfNotExist(CacheConfiguration cacheConfiguration) {
      JedisPoolConfig jedisPoolConfig = new JedisPoolConfig();
      jedisPoolConfig.setMaxTotal(cacheConfiguration.getMaxTotal());
      jedisPoolConfig.setMaxIdle(cacheConfiguration.getMaxIdle());
      jedisPoolConfig.setBlockWhenExhausted(true);
      jedisPoolConfig.setMaxWaitMillis(cacheConfiguration.getReadTimeoutInMilliSeconds());
      boolean ssl = false;
      SSLSocketFactory sslSocketFactory = null;
      SSLParameters sslParameters = null;
      if (cacheConfiguration.isTlsEnabled()) {
         ssl = true;
         sslSocketFactory = getSSLSocketFactory();
         sslParameters = getSSLParameters();
      }

      if (cacheConfiguration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_CLUSTER) {
         if (cacheConfigVsJedisPool == null) {
            cacheConfigVsJedisPool = new HashMap<>();
         }

         if (!cacheConfigVsJedisPool.containsKey(cacheConfiguration)) {
            if (cacheConfiguration.getUsername() == null) {
               cacheConfigVsJedisPool.put(
                  cacheConfiguration,
                  new JedisPool(
                     jedisPoolConfig,
                     cacheConfiguration.getClusterIP(),
                     cacheConfiguration.getClusterPort(),
                     cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                     cacheConfiguration.getReadTimeoutInMilliSeconds(),
                     cacheConfiguration.getPassword(),
                     cacheConfiguration.getDb(),
                     null,
                     ssl,
                     sslSocketFactory,
                     sslParameters,
                     null
                  )
               );
            } else {
               cacheConfigVsJedisPool.put(
                  cacheConfiguration,
                  new JedisPool(
                     jedisPoolConfig,
                     cacheConfiguration.getClusterIP(),
                     cacheConfiguration.getClusterPort(),
                     cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                     cacheConfiguration.getReadTimeoutInMilliSeconds(),
                     cacheConfiguration.getUsername(),
                     cacheConfiguration.getPassword(),
                     cacheConfiguration.getDb(),
                     null,
                     ssl,
                     sslSocketFactory,
                     sslParameters,
                     null
                  )
               );
            }
         }
      } else {
         if (cacheConfigVsJedisSentinelPool == null) {
            cacheConfigVsJedisSentinelPool = new HashMap<>();
         }

         if (!cacheConfigVsJedisSentinelPool.containsKey(cacheConfiguration)) {
            if (cacheConfiguration.getUsername() == null) {
               cacheConfigVsJedisSentinelPool.put(
                  cacheConfiguration,
                  new JedisSentinelPool(
                     cacheConfiguration.getMasterName(),
                     cacheConfiguration.getSentinels(),
                     jedisPoolConfig,
                     cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                     cacheConfiguration.getReadTimeoutInMilliSeconds(),
                     cacheConfiguration.getPassword(),
                     cacheConfiguration.getDb()
                  )
               );
            } else {
               cacheConfigVsJedisSentinelPool.put(
                  cacheConfiguration,
                  new JedisSentinelPool(
                     cacheConfiguration.getMasterName(),
                     cacheConfiguration.getSentinels(),
                     jedisPoolConfig,
                     cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                     cacheConfiguration.getReadTimeoutInMilliSeconds(),
                     cacheConfiguration.getUsername(),
                     cacheConfiguration.getPassword(),
                     cacheConfiguration.getDb()
                  )
               );
            }
         }
      }
   }

   public static SSLSocketFactory getSSLSocketFactory() {
      if (Objects.isNull(sslSocketFactory)) {
         synchronized (RedisConnectionPoolHandler.class) {
            if (Objects.isNull(sslSocketFactory)) {
               try {
                  SSLContext ctx = SSLContext.getInstance("TLSv1.2");
                  ctx.init(null, trustAllCerts, new SecureRandom());
                  sslSocketFactory = ctx.getSocketFactory();
               } catch (Exception var3) {
                  throw new RuntimeException(var3);
               }
            }
         }
      }

      return sslSocketFactory;
   }

   public static SSLParameters getSSLParameters() {
      if (Objects.isNull(sslParameters)) {
         synchronized (RedisConnectionPoolHandler.class) {
            if (Objects.isNull(sslParameters)) {
               SSLParameters sslParams = new SSLParameters();
               sslParams.setProtocols(new String[]{"TLSv1.2"});
               sslParameters = sslParams;
            }
         }
      }

      return sslParameters;
   }

   static Jedis getJedisObjFromJedisPool(CacheConfiguration cacheConfiguration) {
      createJedisPoolIfNotExist(cacheConfiguration);
      RedisConnectionCall connectionCall = SecurityFilterProperties.isRedisInstrumentationDisabled()
         ? null
         : instrumentJedisConnnectionCall(cacheConfiguration);
      Jedis jedis = null;

      try {
         jedis = cacheConfiguration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_CLUSTER
            ? cacheConfigVsJedisPool.get(cacheConfiguration).getResource()
            : cacheConfigVsJedisSentinelPool.get(cacheConfiguration).getResource();
         if (connectionCall != null) {
            connectionCall.complete();
         }
      } catch (JedisException var4) {
         if (connectionCall != null) {
            connectionCall.complete(var4);
         }

         throw var4;
      }

      return (Jedis)(SecurityFilterProperties.isRedisInstrumentationDisabled() ? jedis : getInstrumentedJedis(jedis, cacheConfiguration));
   }

   private static RedisConnectionCall instrumentJedisConnnectionCall(CacheConfiguration cacheConfiguration) {
      String ip = cacheConfiguration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_CLUSTER
         ? cacheConfiguration.getClusterIP()
         : getMasterIPFromSentinelPool(cacheConfiguration);
      RedisConnectionCall connectionCall = RedisConnectionCall.newInstance(ip, cacheConfiguration.getPoolName(), cacheConfiguration.getDb());
      connectionCall.start();
      return connectionCall;
   }

   private static String getMasterIPFromSentinelPool(CacheConfiguration cacheConfiguration) {
      return cacheConfigVsJedisSentinelPool.get(cacheConfiguration).getCurrentHostMaster().getHost();
   }

   private static InstrumentedJedis getInstrumentedJedis(Jedis jedis, CacheConfiguration cacheConfiguration) {
      String ip = cacheConfiguration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_CLUSTER
         ? cacheConfiguration.getClusterIP()
         : getMasterIPFromSentinelPool(cacheConfiguration);
      String poolname = cacheConfiguration.getPoolName();
      return new InstrumentedJedis(jedis, ip, poolname);
   }

   static void returnJedisObjToPool(Jedis jedis, CacheConfiguration cacheConfiguration) {
      try {
         if (jedis != null) {
            jedis.close();
         }
      } catch (JedisException var3) {
         throw var3;
      }
   }

   public static void destroy() {
      if (cacheConfigVsJedisPool != null) {
         for (JedisPool jedisPool : cacheConfigVsJedisPool.values()) {
            if (!jedisPool.isClosed()) {
               jedisPool.destroy();
            }
         }
      }

      if (cacheConfigVsJedisSentinelPool != null) {
         for (JedisSentinelPool jedisSentinelPool : cacheConfigVsJedisSentinelPool.values()) {
            if (!jedisSentinelPool.isClosed()) {
               jedisSentinelPool.destroy();
            }
         }
      }
   }
}
