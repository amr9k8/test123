package com.zoho.security.cache;

import com.adventnet.iam.security.EncryptUtil;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.iam.security.ThrottlesRule;
import com.zoho.conf.Configuration;
import com.zoho.security.api.Range;
import com.zoho.security.util.HashUtil;
import com.zoho.waf.util.StringUtil;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public class CacheConfiguration {
   private String clusterIP;
   private int clusterPort = 6379;
   private Set<String> sentinels;
   private String masterName;
   private String poolName;
   private boolean tlsEnabled = false;
   private boolean appTeamCluster = true;
   private boolean credentialsProvided = false;
   private boolean isSasDependant = true;
   private String category = "default";
   private int shard;
   private int db = 1;
   private Range<Long> range = (Range<Long>)Range.createRange(Long.MIN_VALUE, Long.MAX_VALUE, null);
   private int maxTotal = 8;
   private int maxIdle = 8;
   private int readTimeoutInMilliSeconds = 5000;
   private int connectionTimeoutInMilliSeconds = 2000;
   private int maxWaitMillis = 2000;
   private String username = null;
   private String password = null;
   private CacheConfiguration.ConfigurationType configurationType;
   private String shardType = ThrottlesRule.UserKeysName.ZUID.name();
   public static final Logger LOGGER = Logger.getLogger(CacheConfiguration.class.getName());

   public CacheConfiguration(Element cacheConfigElement) {
      this.configurationType = "".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SENTINELS.getAttributeName()))
         ? CacheConfiguration.ConfigurationType.REDIS_CLUSTER
         : CacheConfiguration.ConfigurationType.REDIS_SENTINEL;
      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.APP_TEAM_CLUSTER.getAttributeName()))) {
         this.appTeamCluster = Boolean.parseBoolean(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.APP_TEAM_CLUSTER.getAttributeName()));
      }

      if (this.configurationType == CacheConfiguration.ConfigurationType.REDIS_CLUSTER) {
         if (!this.appTeamCluster) {
            this.setWafRedisClusterCEProperty();
         } else {
            this.clusterIP = cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CLUSTER_IP.getAttributeName());
         }

         if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SAS_DEPENDANT.getAttributeName()))) {
            this.isSasDependant = Boolean.parseBoolean(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SAS_DEPENDANT.getAttributeName()));
         }

         if (!this.isSasDependant && !"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CLUSTER_PORT.getAttributeName()))) {
            this.clusterPort = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CLUSTER_PORT.getAttributeName()));
         }
      } else {
         this.sentinels = new HashSet<>();

         for (String sentinel : cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SENTINELS.getAttributeName()).split(",")) {
            this.sentinels.add(sentinel.trim());
         }

         this.masterName = cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MASTER_NAME.getAttributeName());
         this.isSasDependant = false;
      }

      this.poolName = cacheConfigElement.getAttribute(CacheConfiguration.Attributes.POOL_NAME.getAttributeName());
      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CATEGORY.getAttributeName()))) {
         this.category = cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CATEGORY.getAttributeName());
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD.getAttributeName()))) {
         this.shard = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD.getAttributeName()))) {
         this.shard = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.DB.getAttributeName()))) {
         this.db = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.DB.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD_TYPE.getAttributeName()))) {
         this.shardType = StringUtil.toUpperCase(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.SHARD_TYPE.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_TOTAL.getAttributeName()))) {
         int maxTotalValue = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_TOTAL.getAttributeName()));
         if (maxTotalValue != 0) {
            this.maxTotal = this.appTeamCluster ? maxTotalValue : this.getWafRedisMaxTotal(maxTotalValue);
         }
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_IDLE.getAttributeName()))) {
         int maxIdleValue = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_IDLE.getAttributeName()));
         if (maxIdleValue != 0) {
            this.maxIdle = this.appTeamCluster ? maxIdleValue : this.getWafRedisMaxIdle(maxIdleValue);
         }
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.READ_TIMEOUT.getAttributeName()))) {
         this.readTimeoutInMilliSeconds = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.READ_TIMEOUT.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CONNECTION_TIMEOUT.getAttributeName()))) {
         this.connectionTimeoutInMilliSeconds = Integer.valueOf(
            cacheConfigElement.getAttribute(CacheConfiguration.Attributes.CONNECTION_TIMEOUT.getAttributeName())
         );
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_WAIT_TIME.getAttributeName()))) {
         this.maxWaitMillis = Integer.valueOf(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.MAX_WAIT_TIME.getAttributeName()));
      }

      if (!"".equals(cacheConfigElement.getAttribute(CacheConfiguration.Attributes.RANGES.getAttributeName()))) {
         String[] splittedValues = cacheConfigElement.getAttribute(CacheConfiguration.Attributes.RANGES.getAttributeName()).split("/");
         this.range = (Range<Long>)Range.createRange(Long.valueOf(splittedValues[0].trim()), Long.valueOf(splittedValues[1].trim()), null);
      }
   }

   public CacheConfiguration(String poolName, String clusterIP, int clusterPort, boolean appTeamCluster) {
      this.poolName = poolName;
      this.clusterPort = clusterPort;
      this.configurationType = CacheConfiguration.ConfigurationType.REDIS_CLUSTER;
      if (!appTeamCluster) {
         this.appTeamCluster = false;
         this.setWafRedisClusterCEProperty();
      } else {
         this.clusterIP = clusterIP;
      }
   }

   public CacheConfiguration(String poolName, String clusterIP, int clusterPort) {
      this(poolName, clusterIP, clusterPort, true);
   }

   public CacheConfiguration(String poolName, boolean appTeamCluster) {
      this(poolName, null, 6379, appTeamCluster);
   }

   public CacheConfiguration(String poolName) {
      this(poolName, null, 6379, true);
   }

   public CacheConfiguration(String poolName, String clusterIP, int clusterPort, boolean isSasdependant, String username, String password) {
      this(poolName, clusterIP, clusterPort);
      this.isSasDependant = isSasdependant;
      if (!isSasdependant && username != null || password != null) {
         this.username = username;
         this.password = password;
         this.credentialsProvided = true;
      }
   }

   public CacheConfiguration(String poolName, String masterName, Set<String> sentinels) {
      this.poolName = poolName;
      this.masterName = masterName;
      this.sentinels = sentinels;
      this.isSasDependant = false;
      this.configurationType = CacheConfiguration.ConfigurationType.REDIS_SENTINEL;
   }

   public CacheConfiguration(String poolName, String masterName, Set<String> sentinels, String username, String password) {
      this(poolName, masterName, sentinels);
      if (username != null || password != null) {
         this.username = username;
         this.password = password;
         this.credentialsProvided = true;
      }
   }

   private void setWafRedisClusterCEProperty() {
      this.tlsEnabled = Boolean.parseBoolean(Configuration.getString("waf.redis.tls.enable"));
      this.clusterPort = this.tlsEnabled ? 6380 : this.clusterPort;
      String tempClusterDomain = Configuration.getString("waf.redis.temp.cluster.domain");
      if (SecurityUtil.isValid(tempClusterDomain)) {
         this.clusterIP = tempClusterDomain;

         try {
            this.username = EncryptUtil.checkAndDecrypt(Configuration.getString("waf.redis.temp.cluster.credential.enc.username"));
            this.password = EncryptUtil.checkAndDecrypt(Configuration.getString("waf.redis.temp.cluster.credential.enc.password"));
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception occured while decrypting waf temp redis credential. Error-msg : {0}", new Object[]{var4.getMessage()});
         }
      } else {
         this.clusterIP = "waf-redis";

         try {
            this.username = EncryptUtil.checkAndDecrypt(Configuration.getString("waf.redis.credential.enc.username"));
            this.password = EncryptUtil.checkAndDecrypt(Configuration.getString("waf.redis.credential.enc.password"));
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occured while decrypting waf-redis credential. Error-msg : {0}", new Object[]{var3.getMessage()});
         }
      }
   }

   private int getWafRedisMaxTotal(int maxTotalValue) {
      String maxTotalConfig = Configuration.getString("waf.redis.config.max.total");
      return maxTotalConfig != null ? Integer.parseInt(maxTotalConfig) : maxTotalValue;
   }

   private int getWafRedisMaxIdle(int maxIdleValue) {
      int maxValue = this.maxTotal;
      int minValue = 8 * this.maxTotal / 10;
      return Math.max(minValue, Math.min(maxValue, maxIdleValue));
   }

   public CacheConfiguration(String poolName, String masterName, Set<String> sentinels, boolean appTeamCluster) {
      this(poolName, masterName, sentinels);
      this.appTeamCluster = appTeamCluster;
   }

   public boolean isInRange(long hash) {
      return this.range.contains(hash);
   }

   public static CacheConfiguration getCacheConfiguration(String key, String poolName, List<CacheConfiguration> cacheConfigurationList) {
      for (CacheConfiguration cacheConfiguration : cacheConfigurationList) {
         if (cacheConfiguration.getPoolName().equals(poolName)) {
            long hash = HashUtil.murmurHash(key);
            if (cacheConfiguration.isInRange(hash)) {
               return cacheConfiguration;
            }
         }
      }

      return null;
   }

   public CacheConfiguration.ConfigurationType getConfigurationType() {
      return this.configurationType;
   }

   public String getClusterIP() {
      return this.clusterIP;
   }

   public void setClusterIP(String clusterIP) {
      this.clusterIP = clusterIP;
   }

   public int getClusterPort() {
      return this.clusterPort;
   }

   public String getMasterName() {
      return this.masterName;
   }

   public Set<String> getSentinels() {
      return this.sentinels;
   }

   public boolean isAppTeamCluster() {
      return this.appTeamCluster;
   }

   public void setIsAppTeamCluster(boolean appTeamCluster) {
      this.appTeamCluster = appTeamCluster;
      if (!appTeamCluster) {
         this.setWafRedisClusterCEProperty();
      }
   }

   public boolean credentialsProvided() {
      return this.credentialsProvided;
   }

   public boolean isSasDependant() {
      return this.isSasDependant;
   }

   public String getCategory() {
      return this.category;
   }

   public void setCategory(String category) {
      this.category = category;
   }

   public int getShard() {
      return this.shard;
   }

   public void setShard(int shard) {
      this.shard = shard;
   }

   public String getPoolName() {
      return this.poolName;
   }

   public String getUsername() {
      return this.username;
   }

   public String getPassword() {
      return this.password;
   }

   public void setUsername(String username) {
      this.username = username;
   }

   public void setPassword(String password) {
      this.password = password;
   }

   public void setDb(int db) {
      this.db = db;
   }

   public int getDb() {
      return this.db;
   }

   public boolean isTlsEnabled() {
      return this.tlsEnabled;
   }

   public void enableZoidSharding() {
      this.shardType = ThrottlesRule.UserKeysName.ZOID.name();
   }

   public void setShardType(String shardType) {
      this.shardType = StringUtil.toUpperCase(shardType);
   }

   public String getShardType() {
      return this.shardType;
   }

   public void setRange(Range<Long> range) {
      this.range = range;
   }

   public Range<Long> getRange() {
      return this.range;
   }

   public void setMaxTotal(int maxTotalValue) {
      if (maxTotalValue != 0) {
         this.maxTotal = this.appTeamCluster ? maxTotalValue : this.getWafRedisMaxTotal(maxTotalValue);
      }
   }

   public int getMaxTotal() {
      return this.maxTotal;
   }

   public void setMaxIdle(int maxIdleValue) {
      if (maxIdleValue != 0) {
         this.maxIdle = this.appTeamCluster ? maxIdleValue : this.getWafRedisMaxIdle(maxIdleValue);
      }
   }

   public int getMaxIdle() {
      return this.maxIdle;
   }

   public void setReadTimeoutInMilliSeconds(int readTimeoutInMilliSeconds) {
      this.readTimeoutInMilliSeconds = readTimeoutInMilliSeconds;
   }

   public int getReadTimeoutInMilliSeconds() {
      return this.readTimeoutInMilliSeconds;
   }

   public void setConnectionTimeoutInMilliSeconds(int connectionTimeoutInMilliSeconds) {
      this.connectionTimeoutInMilliSeconds = connectionTimeoutInMilliSeconds;
   }

   public int getConnectionTimeoutInMilliSeconds() {
      return this.connectionTimeoutInMilliSeconds;
   }

   public void setMaxWaitTimeinMillis(int maxWaitTimeinMillis) {
      this.maxWaitMillis = maxWaitTimeinMillis;
   }

   public int getMaxWaitTimeinMilliSeconds() {
      return this.maxWaitMillis;
   }

   public static CacheConfiguration getCacheConfiguration(
      String cacheSelectionKey, Map<String, List<CacheConfiguration>> poolNameVsCacheConfigurationMap, String poolName
   ) {
      List<CacheConfiguration> cacheConfigurations = poolNameVsCacheConfigurationMap.get(poolName);
      if (cacheConfigurations != null) {
         long hash = HashUtil.murmurHash(cacheSelectionKey);

         for (CacheConfiguration cacheConfiguration : cacheConfigurations) {
            if (cacheConfiguration.isInRange(hash)) {
               return cacheConfiguration;
            }
         }
      }

      return null;
   }

   @Override
   public String toString() {
      StringBuilder strBuilder = new StringBuilder();
      strBuilder.append("CacheConfiguration:: poolName: ");
      strBuilder.append(this.poolName);
      strBuilder.append(", configurationType: ");
      strBuilder.append(this.configurationType);
      strBuilder.append(", clusterIP: ");
      strBuilder.append(this.clusterIP);
      strBuilder.append(", clusterPort: ");
      strBuilder.append(this.clusterPort);
      strBuilder.append(", masterName: ");
      strBuilder.append(this.masterName);
      strBuilder.append(", sentinels: ");
      strBuilder.append(this.sentinels);
      strBuilder.append(", appTeamCluster: ");
      strBuilder.append(this.appTeamCluster);
      strBuilder.append(", isSasDependant: ");
      strBuilder.append(this.isSasDependant);
      strBuilder.append(", db: ");
      strBuilder.append(this.db);
      strBuilder.append(", category: ");
      strBuilder.append(this.category);
      strBuilder.append(", shard: ");
      strBuilder.append(this.shard);
      strBuilder.append(", shardType: ");
      strBuilder.append(this.shardType);
      strBuilder.append(", range: ");
      strBuilder.append(this.range.toString());
      strBuilder.append(", maxTotal: ");
      strBuilder.append(this.maxTotal);
      strBuilder.append(", maxIdle: ");
      strBuilder.append(this.maxIdle);
      strBuilder.append(", readTimeoutInMilliSeconds: ");
      strBuilder.append(this.readTimeoutInMilliSeconds);
      strBuilder.append(", connectionTimeoutInMilliSeconds: ");
      strBuilder.append(this.connectionTimeoutInMilliSeconds);
      strBuilder.append(", maxWaitTimeinMilliSeconds: ");
      strBuilder.append(this.maxWaitMillis);
      return strBuilder.append(".").toString();
   }

   public static enum Attributes {
      POOL_NAME("pool-name"),
      CLUSTER_IP("cluster-ip"),
      CLUSTER_PORT("cluster-port"),
      APP_TEAM_CLUSTER("app-team-cluster"),
      SAS_DEPENDANT("sas-dependant"),
      CATEGORY("category"),
      SHARD("shard"),
      DB("db"),
      SHARD_TYPE("shard-type"),
      RANGES("ranges"),
      MAX_TOTAL("max-total"),
      MAX_IDLE("max-idle"),
      READ_TIMEOUT("read-timeout"),
      CONNECTION_TIMEOUT("connection-timeout"),
      MAX_WAIT_TIME("max-wait-time"),
      MASTER_NAME("master-name"),
      SENTINELS("sentinels");

      private String attributeName = null;

      private Attributes(String attributeName) {
         this.attributeName = attributeName;
      }

      public String getAttributeName() {
         return this.attributeName;
      }
   }

   public static enum ConfigurationType {
      REDIS_CLUSTER,
      REDIS_SENTINEL;
   }
}
