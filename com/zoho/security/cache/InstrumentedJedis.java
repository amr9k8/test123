package com.zoho.security.cache;

import com.zoho.instrument.InstrumentManager;
import com.zoho.instrument.Request;
import com.zoho.instrument.redis.RedisCall;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import redis.clients.jedis.BinaryJedisPubSub;
import redis.clients.jedis.CommandArguments;
import redis.clients.jedis.Connection;
import redis.clients.jedis.GeoCoordinate;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisMonitor;
import redis.clients.jedis.JedisPubSub;
import redis.clients.jedis.Module;
import redis.clients.jedis.Pipeline;
import redis.clients.jedis.StreamEntryID;
import redis.clients.jedis.Transaction;
import redis.clients.jedis.args.BitCountOption;
import redis.clients.jedis.args.BitOP;
import redis.clients.jedis.args.ClientAttributeOption;
import redis.clients.jedis.args.ClientPauseMode;
import redis.clients.jedis.args.ClientType;
import redis.clients.jedis.args.ClusterFailoverOption;
import redis.clients.jedis.args.ClusterResetType;
import redis.clients.jedis.args.ExpiryOption;
import redis.clients.jedis.args.FlushMode;
import redis.clients.jedis.args.FunctionRestorePolicy;
import redis.clients.jedis.args.GeoUnit;
import redis.clients.jedis.args.ListDirection;
import redis.clients.jedis.args.ListPosition;
import redis.clients.jedis.args.SaveMode;
import redis.clients.jedis.args.SortedSetOption;
import redis.clients.jedis.args.UnblockType;
import redis.clients.jedis.commands.ProtocolCommand;
import redis.clients.jedis.exceptions.JedisException;
import redis.clients.jedis.params.BitPosParams;
import redis.clients.jedis.params.ClientKillParams;
import redis.clients.jedis.params.CommandListFilterByParams;
import redis.clients.jedis.params.FailoverParams;
import redis.clients.jedis.params.GeoAddParams;
import redis.clients.jedis.params.GeoRadiusParam;
import redis.clients.jedis.params.GeoRadiusStoreParam;
import redis.clients.jedis.params.GeoSearchParam;
import redis.clients.jedis.params.GetExParams;
import redis.clients.jedis.params.LCSParams;
import redis.clients.jedis.params.LPosParams;
import redis.clients.jedis.params.LolwutParams;
import redis.clients.jedis.params.MigrateParams;
import redis.clients.jedis.params.ModuleLoadExParams;
import redis.clients.jedis.params.RestoreParams;
import redis.clients.jedis.params.ScanParams;
import redis.clients.jedis.params.SetParams;
import redis.clients.jedis.params.ShutdownParams;
import redis.clients.jedis.params.SortingParams;
import redis.clients.jedis.params.StrAlgoLCSParams;
import redis.clients.jedis.params.XAddParams;
import redis.clients.jedis.params.XAutoClaimParams;
import redis.clients.jedis.params.XClaimParams;
import redis.clients.jedis.params.XPendingParams;
import redis.clients.jedis.params.XReadGroupParams;
import redis.clients.jedis.params.XReadParams;
import redis.clients.jedis.params.XTrimParams;
import redis.clients.jedis.params.ZAddParams;
import redis.clients.jedis.params.ZIncrByParams;
import redis.clients.jedis.params.ZParams;
import redis.clients.jedis.params.ZRangeParams;
import redis.clients.jedis.resps.AccessControlLogEntry;
import redis.clients.jedis.resps.AccessControlUser;
import redis.clients.jedis.resps.CommandDocument;
import redis.clients.jedis.resps.CommandInfo;
import redis.clients.jedis.resps.FunctionStats;
import redis.clients.jedis.resps.GeoRadiusResponse;
import redis.clients.jedis.resps.KeyedListElement;
import redis.clients.jedis.resps.KeyedZSetElement;
import redis.clients.jedis.resps.LCSMatchResult;
import redis.clients.jedis.resps.LibraryInfo;
import redis.clients.jedis.resps.ScanResult;
import redis.clients.jedis.resps.Slowlog;
import redis.clients.jedis.resps.StreamConsumersInfo;
import redis.clients.jedis.resps.StreamEntry;
import redis.clients.jedis.resps.StreamFullInfo;
import redis.clients.jedis.resps.StreamGroupInfo;
import redis.clients.jedis.resps.StreamInfo;
import redis.clients.jedis.resps.StreamPendingEntry;
import redis.clients.jedis.resps.StreamPendingSummary;
import redis.clients.jedis.resps.Tuple;
import redis.clients.jedis.util.KeyValue;

public class InstrumentedJedis extends Jedis {
   private Jedis jedis;
   private String ip;
   private Integer connectionId;
   private String poolName;

   public InstrumentedJedis(Jedis jedis, String ip, String poolName) {
      this.jedis = jedis;
      this.ip = ip;
      this.poolName = poolName;
      Request req = InstrumentManager.getCurrentRequest();
      if (req != null) {
         this.connectionId = req.getConnectionId(10, ip);
      }
   }

   public String getPoolName() {
      return this.poolName;
   }

   public void setPoolName(String poolName) {
      this.poolName = poolName;
   }

   public void close() {
      try {
         this.jedis.close();
         Request req = InstrumentManager.getCurrentRequest();
         if (req != null) {
            req.connectionReturned(this.connectionId);
         }
      } catch (JedisException var2) {
         throw var2;
      }
   }

   public List<String> aclCat() {
      RedisCall call = RedisCall.getInstance("aclCat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.aclCat();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<byte[]> aclCat(byte[] category) {
      RedisCall call = RedisCall.getInstance("aclCat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclCat(category);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> aclCat(String category) {
      RedisCall call = RedisCall.getInstance("aclCat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.aclCat(category);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> aclCatBinary() {
      RedisCall call = RedisCall.getInstance("aclCatBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclCatBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long aclDelUser(byte[] name, byte[]... names) {
      RedisCall call = RedisCall.getInstance("aclDelUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.aclDelUser(name, names);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long aclDelUser(byte[] name) {
      RedisCall call = RedisCall.getInstance("aclDelUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.aclDelUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long aclDelUser(String name) {
      RedisCall call = RedisCall.getInstance("aclDelUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.aclDelUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long aclDelUser(String name, String... names) {
      RedisCall call = RedisCall.getInstance("aclDelUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.aclDelUser(name, names);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String aclDryRun(String username, CommandArguments commandArgs) {
      RedisCall call = RedisCall.getInstance("aclDryRun");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclDryRun(username, commandArgs);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String aclDryRun(String username, String command, String... args) {
      RedisCall call = RedisCall.getInstance("aclDryRun");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclDryRun(username, command, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] aclDryRunBinary(byte[] username, CommandArguments commandArgs) {
      RedisCall call = RedisCall.getInstance("aclDryRunBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.aclDryRunBinary(username, commandArgs);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] aclDryRunBinary(byte[] username, byte[] command, byte[]... args) {
      RedisCall call = RedisCall.getInstance("aclDryRunBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.aclDryRunBinary(username, command, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String aclGenPass(int bits) {
      RedisCall call = RedisCall.getInstance("aclGenPass");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclGenPass(bits);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String aclGenPass() {
      RedisCall call = RedisCall.getInstance("aclGenPass");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclGenPass();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] aclGenPassBinary() {
      RedisCall call = RedisCall.getInstance("aclGenPassBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.aclGenPassBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] aclGenPassBinary(int bits) {
      RedisCall call = RedisCall.getInstance("aclGenPassBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.aclGenPassBinary(bits);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public AccessControlUser aclGetUser(byte[] name) {
      RedisCall call = RedisCall.getInstance("aclGetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         AccessControlUser returnValue = this.jedis.aclGetUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public AccessControlUser aclGetUser(String name) {
      RedisCall call = RedisCall.getInstance("aclGetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         AccessControlUser returnValue = this.jedis.aclGetUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> aclList() {
      RedisCall call = RedisCall.getInstance("aclList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.aclList();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<byte[]> aclListBinary() {
      RedisCall call = RedisCall.getInstance("aclListBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclListBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String aclLoad() {
      RedisCall call = RedisCall.getInstance("aclLoad");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclLoad();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<AccessControlLogEntry> aclLog(int limit) {
      RedisCall call = RedisCall.getInstance("aclLog");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<AccessControlLogEntry> returnValue = this.jedis.aclLog(limit);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<AccessControlLogEntry> aclLog() {
      RedisCall call = RedisCall.getInstance("aclLog");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<AccessControlLogEntry> returnValue = this.jedis.aclLog();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<byte[]> aclLogBinary(int limit) {
      RedisCall call = RedisCall.getInstance("aclLogBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclLogBinary(limit);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> aclLogBinary() {
      RedisCall call = RedisCall.getInstance("aclLogBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclLogBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String aclLogReset() {
      RedisCall call = RedisCall.getInstance("aclLogReset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclLogReset();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String aclSave() {
      RedisCall call = RedisCall.getInstance("aclSave");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclSave();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String aclSetUser(byte[] name, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("aclSetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclSetUser(name, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String aclSetUser(byte[] name) {
      RedisCall call = RedisCall.getInstance("aclSetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclSetUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String aclSetUser(String name, String... params) {
      RedisCall call = RedisCall.getInstance("aclSetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclSetUser(name, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String aclSetUser(String name) {
      RedisCall call = RedisCall.getInstance("aclSetUser");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclSetUser(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> aclUsers() {
      RedisCall call = RedisCall.getInstance("aclUsers");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.aclUsers();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<byte[]> aclUsersBinary() {
      RedisCall call = RedisCall.getInstance("aclUsersBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.aclUsersBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String aclWhoAmI() {
      RedisCall call = RedisCall.getInstance("aclWhoAmI");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.aclWhoAmI();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] aclWhoAmIBinary() {
      RedisCall call = RedisCall.getInstance("aclWhoAmIBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.aclWhoAmIBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long append(String key, String value) {
      RedisCall call = RedisCall.getInstance("append");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.append(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long append(byte[] key, byte[] value) {
      RedisCall call = RedisCall.getInstance("append");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.append(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String asking() {
      RedisCall call = RedisCall.getInstance("asking");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.asking();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String auth(String user, String password) {
      RedisCall call = RedisCall.getInstance("auth");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.auth(user, password);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String auth(String password) {
      RedisCall call = RedisCall.getInstance("auth");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.auth(password);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String bgrewriteaof() {
      RedisCall call = RedisCall.getInstance("bgrewriteaof");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.bgrewriteaof();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String bgsave() {
      RedisCall call = RedisCall.getInstance("bgsave");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.bgsave();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String bgsaveSchedule() {
      RedisCall call = RedisCall.getInstance("bgsaveSchedule");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.bgsaveSchedule();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long bitcount(byte[] key) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long bitcount(byte[] key, long start, long end) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long bitcount(String key, long start, long end, BitCountOption option) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key, start, end, option);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long bitcount(String key) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long bitcount(byte[] key, long start, long end, BitCountOption option) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key, start, end, option);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long bitcount(String key, long start, long end) {
      RedisCall call = RedisCall.getInstance("bitcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.bitcount(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<Long> bitfield(String key, String... arguments) {
      RedisCall call = RedisCall.getInstance("bitfield");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Long> returnValue = this.jedis.bitfield(key, arguments);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Long> bitfield(byte[] key, byte[]... arguments) {
      RedisCall call = RedisCall.getInstance("bitfield");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Long> returnValue = this.jedis.bitfield(key, arguments);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Long> bitfieldReadonly(byte[] key, byte[]... arguments) {
      RedisCall call = RedisCall.getInstance("bitfieldReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Long> returnValue = this.jedis.bitfieldReadonly(key, arguments);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Long> bitfieldReadonly(String key, String... arguments) {
      RedisCall call = RedisCall.getInstance("bitfieldReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Long> returnValue = this.jedis.bitfieldReadonly(key, arguments);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long bitop(BitOP op, byte[] destKey, byte[]... srcKeys) {
      RedisCall call = RedisCall.getInstance("bitop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitop(op, destKey, srcKeys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long bitop(BitOP op, String destKey, String... srcKeys) {
      RedisCall call = RedisCall.getInstance("bitop");
      call.setClusterIp(this.ip);
      call.setKey(destKey);
      call.start();

      try {
         long returnValue = this.jedis.bitop(op, destKey, srcKeys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long bitpos(String key, boolean value, BitPosParams params) {
      RedisCall call = RedisCall.getInstance("bitpos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.bitpos(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long bitpos(byte[] key, boolean value, BitPosParams params) {
      RedisCall call = RedisCall.getInstance("bitpos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitpos(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long bitpos(String key, boolean value) {
      RedisCall call = RedisCall.getInstance("bitpos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.bitpos(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long bitpos(byte[] key, boolean value) {
      RedisCall call = RedisCall.getInstance("bitpos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.bitpos(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String blmove(String srcKey, String dstKey, ListDirection from, ListDirection to, double timeout) {
      RedisCall call = RedisCall.getInstance("blmove");
      call.setClusterIp(this.ip);
      call.setKey(dstKey);
      call.start();

      try {
         String returnValue = this.jedis.blmove(srcKey, dstKey, from, to, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public byte[] blmove(byte[] srcKey, byte[] dstKey, ListDirection from, ListDirection to, double timeout) {
      RedisCall call = RedisCall.getInstance("blmove");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.blmove(srcKey, dstKey, from, to, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public KeyValue<String, List<String>> blmpop(long timeout, ListDirection direction, int count, String... keys) {
      RedisCall call = RedisCall.getInstance("blmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<String>> returnValue = this.jedis.blmpop(timeout, direction, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public KeyValue<String, List<String>> blmpop(long timeout, ListDirection direction, String... keys) {
      RedisCall call = RedisCall.getInstance("blmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<String>> returnValue = this.jedis.blmpop(timeout, direction, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyValue<byte[], List<byte[]>> blmpop(long timeout, ListDirection direction, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("blmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<byte[]>> returnValue = this.jedis.blmpop(timeout, direction, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyValue<byte[], List<byte[]>> blmpop(long timeout, ListDirection direction, int count, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("blmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<byte[]>> returnValue = this.jedis.blmpop(timeout, direction, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> blpop(int timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         List<String> returnValue = this.jedis.blpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> blpop(int timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.blpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyedListElement blpop(double timeout, String key) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         KeyedListElement returnValue = this.jedis.blpop(timeout, key);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> blpop(int timeout, String key) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.blpop(timeout, key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> blpop(double timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.blpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyedListElement blpop(double timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("blpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyedListElement returnValue = this.jedis.blpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> brpop(double timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.brpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> brpop(int timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.brpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyedListElement brpop(double timeout, String key) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         KeyedListElement returnValue = this.jedis.brpop(timeout, key);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> brpop(int timeout, String key) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.brpop(timeout, key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyedListElement brpop(double timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyedListElement returnValue = this.jedis.brpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> brpop(int timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("brpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         List<String> returnValue = this.jedis.brpop(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] brpoplpush(byte[] source, byte[] destination, int timeout) {
      RedisCall call = RedisCall.getInstance("brpoplpush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.brpoplpush(source, destination, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String brpoplpush(String source, String destination, int timeout) {
      RedisCall call = RedisCall.getInstance("brpoplpush");
      call.setClusterIp(this.ip);
      call.setKey(source);
      call.start();

      try {
         String returnValue = this.jedis.brpoplpush(source, destination, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyValue<byte[], List<Tuple>> bzmpop(long timeout, SortedSetOption option, int count, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("bzmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<Tuple>> returnValue = this.jedis.bzmpop(timeout, option, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public KeyValue<String, List<Tuple>> bzmpop(long timeout, SortedSetOption option, int count, String... keys) {
      RedisCall call = RedisCall.getInstance("bzmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<Tuple>> returnValue = this.jedis.bzmpop(timeout, option, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public KeyValue<byte[], List<Tuple>> bzmpop(long timeout, SortedSetOption option, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("bzmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<Tuple>> returnValue = this.jedis.bzmpop(timeout, option, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyValue<String, List<Tuple>> bzmpop(long timeout, SortedSetOption option, String... keys) {
      RedisCall call = RedisCall.getInstance("bzmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<Tuple>> returnValue = this.jedis.bzmpop(timeout, option, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyedZSetElement bzpopmax(double timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("bzpopmax");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyedZSetElement returnValue = this.jedis.bzpopmax(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> bzpopmax(double timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("bzpopmax");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.bzpopmax(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyedZSetElement bzpopmin(double timeout, String... keys) {
      RedisCall call = RedisCall.getInstance("bzpopmin");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyedZSetElement returnValue = this.jedis.bzpopmin(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> bzpopmin(double timeout, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("bzpopmin");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.bzpopmin(timeout, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String clientGetname() {
      RedisCall call = RedisCall.getInstance("clientGetname");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientGetname();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] clientGetnameBinary() {
      RedisCall call = RedisCall.getInstance("clientGetnameBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.clientGetnameBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long clientId() {
      RedisCall call = RedisCall.getInstance("clientId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clientId();
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clientInfo() {
      RedisCall call = RedisCall.getInstance("clientInfo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientInfo();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] clientInfoBinary() {
      RedisCall call = RedisCall.getInstance("clientInfoBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.clientInfoBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientKill(String ipPort) {
      RedisCall call = RedisCall.getInstance("clientKill");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientKill(ipPort);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clientKill(byte[] ipPort) {
      RedisCall call = RedisCall.getInstance("clientKill");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientKill(ipPort);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long clientKill(ClientKillParams params) {
      RedisCall call = RedisCall.getInstance("clientKill");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clientKill(params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clientKill(String ip, int port) {
      RedisCall call = RedisCall.getInstance("clientKill");
      call.setClusterIp(ip);
      call.start();

      try {
         String returnValue = this.jedis.clientKill(ip, port);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clientList(ClientType type) {
      RedisCall call = RedisCall.getInstance("clientList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientList(type);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clientList() {
      RedisCall call = RedisCall.getInstance("clientList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientList();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientList(long... clientIds) {
      RedisCall call = RedisCall.getInstance("clientList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientList(clientIds);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] clientListBinary() {
      RedisCall call = RedisCall.getInstance("clientListBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.clientListBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] clientListBinary(ClientType type) {
      RedisCall call = RedisCall.getInstance("clientListBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.clientListBinary(type);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] clientListBinary(long... clientIds) {
      RedisCall call = RedisCall.getInstance("clientListBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.clientListBinary(clientIds);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clientNoEvictOff() {
      RedisCall call = RedisCall.getInstance("clientNoEvictOff");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientNoEvictOff();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientNoEvictOn() {
      RedisCall call = RedisCall.getInstance("clientNoEvictOn");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientNoEvictOn();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientNoTouchOff() {
      RedisCall call = RedisCall.getInstance("clientNoTouchOff");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientNoTouchOff();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientNoTouchOn() {
      RedisCall call = RedisCall.getInstance("clientNoTouchOn");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientNoTouchOn();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clientPause(long timeout, ClientPauseMode mode) {
      RedisCall call = RedisCall.getInstance("clientPause");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientPause(timeout, mode);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String clientPause(long timeout) {
      RedisCall call = RedisCall.getInstance("clientPause");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientPause(timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clientSetInfo(ClientAttributeOption attr, String value) {
      RedisCall call = RedisCall.getInstance("clientSetInfo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientSetInfo(attr, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clientSetInfo(ClientAttributeOption attr, byte[] value) {
      RedisCall call = RedisCall.getInstance("clientSetInfo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientSetInfo(attr, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clientSetname(String name) {
      RedisCall call = RedisCall.getInstance("clientSetname");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientSetname(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clientSetname(byte[] name) {
      RedisCall call = RedisCall.getInstance("clientSetname");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientSetname(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long clientUnblock(long clientId) {
      RedisCall call = RedisCall.getInstance("clientUnblock");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clientUnblock(clientId);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long clientUnblock(long clientId, UnblockType unblockType) {
      RedisCall call = RedisCall.getInstance("clientUnblock");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clientUnblock(clientId, unblockType);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String clientUnpause() {
      RedisCall call = RedisCall.getInstance("clientUnpause");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clientUnpause();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterAddSlots(int... slots) {
      RedisCall call = RedisCall.getInstance("clusterAddSlots");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterAddSlots(slots);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterAddSlotsRange(int... ranges) {
      RedisCall call = RedisCall.getInstance("clusterAddSlotsRange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterAddSlotsRange(ranges);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterBumpEpoch() {
      RedisCall call = RedisCall.getInstance("clusterBumpEpoch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterBumpEpoch();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long clusterCountFailureReports(String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterCountFailureReports");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clusterCountFailureReports(nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long clusterCountKeysInSlot(int slot) {
      RedisCall call = RedisCall.getInstance("clusterCountKeysInSlot");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.clusterCountKeysInSlot(slot);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterDelSlots(int... slots) {
      RedisCall call = RedisCall.getInstance("clusterDelSlots");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterDelSlots(slots);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterDelSlotsRange(int... ranges) {
      RedisCall call = RedisCall.getInstance("clusterDelSlotsRange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterDelSlotsRange(ranges);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterFailover() {
      RedisCall call = RedisCall.getInstance("clusterFailover");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterFailover();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterFailover(ClusterFailoverOption failoverOption) {
      RedisCall call = RedisCall.getInstance("clusterFailover");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterFailover(failoverOption);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterFlushSlots() {
      RedisCall call = RedisCall.getInstance("clusterFlushSlots");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterFlushSlots();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterForget(String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterForget");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterForget(nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> clusterGetKeysInSlot(int slot, int count) {
      RedisCall call = RedisCall.getInstance("clusterGetKeysInSlot");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.clusterGetKeysInSlot(slot, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> clusterGetKeysInSlotBinary(int slot, int count) {
      RedisCall call = RedisCall.getInstance("clusterGetKeysInSlotBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.clusterGetKeysInSlotBinary(slot, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterInfo() {
      RedisCall call = RedisCall.getInstance("clusterInfo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterInfo();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long clusterKeySlot(String key) {
      RedisCall call = RedisCall.getInstance("clusterKeySlot");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.clusterKeySlot(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Map<String, Object>> clusterLinks() {
      RedisCall call = RedisCall.getInstance("clusterLinks");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Map<String, Object>> returnValue = this.jedis.clusterLinks();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterMeet(String ip, int port) {
      RedisCall call = RedisCall.getInstance("clusterMeet");
      call.setClusterIp(ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterMeet(ip, port);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterMyId() {
      RedisCall call = RedisCall.getInstance("clusterMyId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterMyId();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterMyShardId() {
      RedisCall call = RedisCall.getInstance("clusterMyShardId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterMyShardId();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterNodes() {
      RedisCall call = RedisCall.getInstance("clusterNodes");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterNodes();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<String> clusterReplicas(String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterReplicas");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.clusterReplicas(nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterReplicate(String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterReplicate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterReplicate(nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterReset() {
      RedisCall call = RedisCall.getInstance("clusterReset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterReset();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterReset(ClusterResetType resetType) {
      RedisCall call = RedisCall.getInstance("clusterReset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterReset(resetType);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String clusterSaveConfig() {
      RedisCall call = RedisCall.getInstance("clusterSaveConfig");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSaveConfig();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String clusterSetConfigEpoch(long configEpoch) {
      RedisCall call = RedisCall.getInstance("clusterSetConfigEpoch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSetConfigEpoch(configEpoch);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterSetSlotImporting(int slot, String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterSetSlotImporting");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSetSlotImporting(slot, nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterSetSlotMigrating(int slot, String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterSetSlotMigrating");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSetSlotMigrating(slot, nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterSetSlotNode(int slot, String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterSetSlotNode");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSetSlotNode(slot, nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String clusterSetSlotStable(int slot) {
      RedisCall call = RedisCall.getInstance("clusterSetSlotStable");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.clusterSetSlotStable(slot);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> clusterSlaves(String nodeId) {
      RedisCall call = RedisCall.getInstance("clusterSlaves");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.clusterSlaves(nodeId);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Object> clusterSlots() {
      RedisCall call = RedisCall.getInstance("clusterSlots");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.clusterSlots();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long commandCount() {
      RedisCall call = RedisCall.getInstance("commandCount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.commandCount();
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Map<String, CommandDocument> commandDocs(String... commands) {
      RedisCall call = RedisCall.getInstance("commandDocs");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<String, CommandDocument> returnValue = this.jedis.commandDocs(commands);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> commandGetKeys(String... command) {
      RedisCall call = RedisCall.getInstance("commandGetKeys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.commandGetKeys(command);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<KeyValue<String, List<String>>> commandGetKeysAndFlags(String... command) {
      RedisCall call = RedisCall.getInstance("commandGetKeysAndFlags");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<KeyValue<String, List<String>>> returnValue = this.jedis.commandGetKeysAndFlags(command);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Map<String, CommandInfo> commandInfo(String... commands) {
      RedisCall call = RedisCall.getInstance("commandInfo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<String, CommandInfo> returnValue = this.jedis.commandInfo(commands);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> commandList() {
      RedisCall call = RedisCall.getInstance("commandList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.commandList();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<String> commandListFilterBy(CommandListFilterByParams filterByParams) {
      RedisCall call = RedisCall.getInstance("commandListFilterBy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.commandListFilterBy(filterByParams);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> configGet(String pattern) {
      RedisCall call = RedisCall.getInstance("configGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.configGet(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> configGet(String... patterns) {
      RedisCall call = RedisCall.getInstance("configGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.configGet(patterns);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> configGet(byte[] pattern) {
      RedisCall call = RedisCall.getInstance("configGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.configGet(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> configGet(byte[]... patterns) {
      RedisCall call = RedisCall.getInstance("configGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.configGet(patterns);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String configResetStat() {
      RedisCall call = RedisCall.getInstance("configResetStat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configResetStat();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String configRewrite() {
      RedisCall call = RedisCall.getInstance("configRewrite");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configRewrite();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String configSet(String... parameterValues) {
      RedisCall call = RedisCall.getInstance("configSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configSet(parameterValues);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String configSet(String parameter, String value) {
      RedisCall call = RedisCall.getInstance("configSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configSet(parameter, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String configSet(byte[]... parameterValues) {
      RedisCall call = RedisCall.getInstance("configSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configSet(parameterValues);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String configSet(byte[] parameter, byte[] value) {
      RedisCall call = RedisCall.getInstance("configSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.configSet(parameter, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public boolean copy(String srcKey, String dstKey, int db, boolean replace) {
      RedisCall call = RedisCall.getInstance("copy");
      call.setClusterIp(this.ip);
      call.setKey(dstKey);
      call.start();

      try {
         boolean returnValue = this.jedis.copy(srcKey, dstKey, db, replace);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public boolean copy(byte[] srcKey, byte[] dstKey, boolean replace) {
      RedisCall call = RedisCall.getInstance("copy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.copy(srcKey, dstKey, replace);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean copy(String srcKey, String dstKey, boolean replace) {
      RedisCall call = RedisCall.getInstance("copy");
      call.setClusterIp(this.ip);
      call.setKey(dstKey);
      call.start();

      try {
         boolean returnValue = this.jedis.copy(srcKey, dstKey, replace);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean copy(byte[] srcKey, byte[] dstKey, int db, boolean replace) {
      RedisCall call = RedisCall.getInstance("copy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.copy(srcKey, dstKey, db, replace);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long dbSize() {
      RedisCall call = RedisCall.getInstance("dbSize");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.dbSize();
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long decr(String key) {
      RedisCall call = RedisCall.getInstance("decr");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.decr(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long decr(byte[] key) {
      RedisCall call = RedisCall.getInstance("decr");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.decr(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long decrBy(byte[] key, long decrement) {
      RedisCall call = RedisCall.getInstance("decrBy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.decrBy(key, decrement);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long decrBy(String key, long decrement) {
      RedisCall call = RedisCall.getInstance("decrBy");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.decrBy(key, decrement);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long del(byte[] key) {
      RedisCall call = RedisCall.getInstance("del");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.del(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long del(String... keys) {
      RedisCall call = RedisCall.getInstance("del");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.del(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long del(String key) {
      RedisCall call = RedisCall.getInstance("del");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.del(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long del(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("del");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.del(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] dump(String key) {
      RedisCall call = RedisCall.getInstance("dump");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         byte[] returnValue = this.jedis.dump(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] dump(byte[] key) {
      RedisCall call = RedisCall.getInstance("dump");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.dump(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String echo(String string) {
      RedisCall call = RedisCall.getInstance("echo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.echo(string);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] echo(byte[] string) {
      RedisCall call = RedisCall.getInstance("echo");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.echo(string);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object eval(byte[] script) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object eval(String script, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object eval(byte[] script, int keyCount, byte[]... params) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script, keyCount, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object eval(String script, int keyCount, String... params) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script, keyCount, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object eval(String script) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object eval(byte[] script, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("eval");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.eval(script, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalReadonly(byte[] script, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("evalReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalReadonly(script, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalReadonly(String script, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("evalReadonly");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.evalReadonly(script, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalsha(byte[] sha1, int keyCount, byte[]... params) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1, keyCount, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalsha(String sha1, int keyCount, String... params) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1, keyCount, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalsha(String sha1, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalsha(String sha1) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object evalsha(byte[] sha1, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalsha(byte[] sha1) {
      RedisCall call = RedisCall.getInstance("evalsha");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalsha(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object evalshaReadonly(String sha1, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("evalshaReadonly");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.evalshaReadonly(sha1, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object evalshaReadonly(byte[] sha1, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("evalshaReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.evalshaReadonly(sha1, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long exists(String... keys) {
      RedisCall call = RedisCall.getInstance("exists");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.exists(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long exists(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("exists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.exists(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public boolean exists(byte[] key) {
      RedisCall call = RedisCall.getInstance("exists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.exists(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public boolean exists(String key) {
      RedisCall call = RedisCall.getInstance("exists");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.exists(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long expire(byte[] key, long seconds, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("expire");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.expire(key, seconds, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long expire(byte[] key, long seconds) {
      RedisCall call = RedisCall.getInstance("expire");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.expire(key, seconds);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long expire(String key, long seconds) {
      RedisCall call = RedisCall.getInstance("expire");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.expire(key, seconds);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long expire(String key, long seconds, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("expire");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.expire(key, seconds, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long expireAt(byte[] key, long unixTime) {
      RedisCall call = RedisCall.getInstance("expireAt");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.expireAt(key, unixTime);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long expireAt(byte[] key, long unixTime, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("expireAt");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.expireAt(key, unixTime, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long expireAt(String key, long unixTime) {
      RedisCall call = RedisCall.getInstance("expireAt");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.expireAt(key, unixTime);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long expireAt(String key, long unixTime, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("expireAt");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.expireAt(key, unixTime, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long expireTime(byte[] key) {
      RedisCall call = RedisCall.getInstance("expireTime");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.expireTime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long expireTime(String key) {
      RedisCall call = RedisCall.getInstance("expireTime");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.expireTime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String failover(FailoverParams failoverParams) {
      RedisCall call = RedisCall.getInstance("failover");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.failover(failoverParams);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String failover() {
      RedisCall call = RedisCall.getInstance("failover");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.failover();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String failoverAbort() {
      RedisCall call = RedisCall.getInstance("failoverAbort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.failoverAbort();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Object fcall(byte[] name, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("fcall");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.fcall(name, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object fcall(String name, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("fcall");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.fcall(name, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object fcallReadonly(String name, List<String> keys, List<String> args) {
      RedisCall call = RedisCall.getInstance("fcallReadonly");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Object returnValue = this.jedis.fcallReadonly(name, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Object fcallReadonly(byte[] name, List<byte[]> keys, List<byte[]> args) {
      RedisCall call = RedisCall.getInstance("fcallReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.fcallReadonly(name, keys, args);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String flushAll() {
      RedisCall call = RedisCall.getInstance("flushAll");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.flushAll();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String flushAll(FlushMode flushMode) {
      RedisCall call = RedisCall.getInstance("flushAll");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.flushAll(flushMode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String flushDB(FlushMode flushMode) {
      RedisCall call = RedisCall.getInstance("flushDB");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.flushDB(flushMode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String flushDB() {
      RedisCall call = RedisCall.getInstance("flushDB");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.flushDB();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String functionDelete(String libraryName) {
      RedisCall call = RedisCall.getInstance("functionDelete");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionDelete(libraryName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionDelete(byte[] libraryName) {
      RedisCall call = RedisCall.getInstance("functionDelete");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionDelete(libraryName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] functionDump() {
      RedisCall call = RedisCall.getInstance("functionDump");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.functionDump();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String functionFlush() {
      RedisCall call = RedisCall.getInstance("functionFlush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionFlush();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String functionFlush(FlushMode mode) {
      RedisCall call = RedisCall.getInstance("functionFlush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionFlush(mode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionKill() {
      RedisCall call = RedisCall.getInstance("functionKill");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionKill();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Object> functionList(byte[] libraryNamePattern) {
      RedisCall call = RedisCall.getInstance("functionList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.functionList(libraryNamePattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<LibraryInfo> functionList() {
      RedisCall call = RedisCall.getInstance("functionList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<LibraryInfo> returnValue = this.jedis.functionList();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<LibraryInfo> functionList(String libraryNamePattern) {
      RedisCall call = RedisCall.getInstance("functionList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<LibraryInfo> returnValue = this.jedis.functionList(libraryNamePattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Object> functionListBinary() {
      RedisCall call = RedisCall.getInstance("functionListBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.functionListBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<LibraryInfo> functionListWithCode() {
      RedisCall call = RedisCall.getInstance("functionListWithCode");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<LibraryInfo> returnValue = this.jedis.functionListWithCode();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Object> functionListWithCode(byte[] libraryNamePattern) {
      RedisCall call = RedisCall.getInstance("functionListWithCode");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.functionListWithCode(libraryNamePattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<LibraryInfo> functionListWithCode(String libraryNamePattern) {
      RedisCall call = RedisCall.getInstance("functionListWithCode");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<LibraryInfo> returnValue = this.jedis.functionListWithCode(libraryNamePattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Object> functionListWithCodeBinary() {
      RedisCall call = RedisCall.getInstance("functionListWithCodeBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.functionListWithCodeBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String functionLoad(String functionCode) {
      RedisCall call = RedisCall.getInstance("functionLoad");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionLoad(functionCode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionLoad(byte[] functionCode) {
      RedisCall call = RedisCall.getInstance("functionLoad");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionLoad(functionCode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionLoadReplace(String functionCode) {
      RedisCall call = RedisCall.getInstance("functionLoadReplace");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionLoadReplace(functionCode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionLoadReplace(byte[] functionCode) {
      RedisCall call = RedisCall.getInstance("functionLoadReplace");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionLoadReplace(functionCode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionRestore(byte[] serializedValue) {
      RedisCall call = RedisCall.getInstance("functionRestore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionRestore(serializedValue);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String functionRestore(byte[] serializedValue, FunctionRestorePolicy policy) {
      RedisCall call = RedisCall.getInstance("functionRestore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.functionRestore(serializedValue, policy);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public FunctionStats functionStats() {
      RedisCall call = RedisCall.getInstance("functionStats");
      call.setClusterIp(this.ip);
      call.start();

      try {
         FunctionStats returnValue = this.jedis.functionStats();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Object functionStatsBinary() {
      RedisCall call = RedisCall.getInstance("functionStatsBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.functionStatsBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long geoadd(byte[] key, GeoAddParams params, Map<byte[], GeoCoordinate> memberCoordinateMap) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, params, memberCoordinateMap);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long geoadd(byte[] key, Map<byte[], GeoCoordinate> memberCoordinateMap) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, memberCoordinateMap);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long geoadd(String key, GeoAddParams params, Map<String, GeoCoordinate> memberCoordinateMap) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, params, memberCoordinateMap);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long geoadd(String key, Map<String, GeoCoordinate> memberCoordinateMap) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, memberCoordinateMap);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long geoadd(String key, double longitude, double latitude, String member) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, longitude, latitude, member);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long geoadd(byte[] key, double longitude, double latitude, byte[] member) {
      RedisCall call = RedisCall.getInstance("geoadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geoadd(key, longitude, latitude, member);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public Double geodist(String key, String member1, String member2, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geodist");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Double returnValue = this.jedis.geodist(key, member1, member2, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public Double geodist(String key, String member1, String member2) {
      RedisCall call = RedisCall.getInstance("geodist");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Double returnValue = this.jedis.geodist(key, member1, member2);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Double geodist(byte[] key, byte[] member1, byte[] member2) {
      RedisCall call = RedisCall.getInstance("geodist");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Double returnValue = this.jedis.geodist(key, member1, member2);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Double geodist(byte[] key, byte[] member1, byte[] member2, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geodist");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Double returnValue = this.jedis.geodist(key, member1, member2, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<String> geohash(String key, String... members) {
      RedisCall call = RedisCall.getInstance("geohash");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.geohash(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> geohash(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("geohash");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.geohash(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<GeoCoordinate> geopos(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("geopos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoCoordinate> returnValue = this.jedis.geopos(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<GeoCoordinate> geopos(String key, String... members) {
      RedisCall call = RedisCall.getInstance("geopos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoCoordinate> returnValue = this.jedis.geopos(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<GeoRadiusResponse> georadius(String key, double longitude, double latitude, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadius");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadius(key, longitude, latitude, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public List<GeoRadiusResponse> georadius(String key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadius");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadius(key, longitude, latitude, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public List<GeoRadiusResponse> georadius(byte[] key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadius");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadius(key, longitude, latitude, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public List<GeoRadiusResponse> georadius(byte[] key, double longitude, double latitude, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadius");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadius(key, longitude, latitude, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public List<GeoRadiusResponse> georadiusByMember(String key, String member, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusByMember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMember(key, member, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<GeoRadiusResponse> georadiusByMember(byte[] key, byte[] member, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusByMember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMember(key, member, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<GeoRadiusResponse> georadiusByMember(String key, String member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusByMember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMember(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> georadiusByMember(byte[] key, byte[] member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusByMember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMember(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> georadiusByMemberReadonly(String key, String member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMemberReadonly(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> georadiusByMemberReadonly(String key, String member, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMemberReadonly(key, member, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<GeoRadiusResponse> georadiusByMemberReadonly(byte[] key, byte[] member, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMemberReadonly(key, member, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<GeoRadiusResponse> georadiusByMemberReadonly(byte[] key, byte[] member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusByMemberReadonly(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long georadiusByMemberStore(byte[] key, byte[] member, double radius, GeoUnit unit, GeoRadiusParam param, GeoRadiusStoreParam storeParam) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.georadiusByMemberStore(key, member, radius, unit, param, storeParam);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public long georadiusByMemberStore(String key, String member, double radius, GeoUnit unit, GeoRadiusParam param, GeoRadiusStoreParam storeParam) {
      RedisCall call = RedisCall.getInstance("georadiusByMemberStore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.georadiusByMemberStore(key, member, radius, unit, param, storeParam);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public List<GeoRadiusResponse> georadiusReadonly(String key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusReadonly(key, longitude, latitude, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public List<GeoRadiusResponse> georadiusReadonly(byte[] key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param) {
      RedisCall call = RedisCall.getInstance("georadiusReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusReadonly(key, longitude, latitude, radius, unit, param);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public List<GeoRadiusResponse> georadiusReadonly(String key, double longitude, double latitude, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusReadonly(key, longitude, latitude, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public List<GeoRadiusResponse> georadiusReadonly(byte[] key, double longitude, double latitude, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("georadiusReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.georadiusReadonly(key, longitude, latitude, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var11) {
         call.complete(var11);
         throw var11;
      }
   }

   public long georadiusStore(byte[] key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param, GeoRadiusStoreParam storeParam) {
      RedisCall call = RedisCall.getInstance("georadiusStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.georadiusStore(key, longitude, latitude, radius, unit, param, storeParam);
         call.complete();
         return returnValue;
      } catch (JedisException var14) {
         call.complete(var14);
         throw var14;
      }
   }

   public long georadiusStore(String key, double longitude, double latitude, double radius, GeoUnit unit, GeoRadiusParam param, GeoRadiusStoreParam storeParam) {
      RedisCall call = RedisCall.getInstance("georadiusStore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.georadiusStore(key, longitude, latitude, radius, unit, param, storeParam);
         call.complete();
         return returnValue;
      } catch (JedisException var14) {
         call.complete(var14);
         throw var14;
      }
   }

   public List<GeoRadiusResponse> geosearch(String key, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<GeoRadiusResponse> geosearch(String key, String member, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, member, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<GeoRadiusResponse> geosearch(String key, GeoCoordinate coord, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, coord, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<GeoRadiusResponse> geosearch(String key, String member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> geosearch(String key, GeoCoordinate coord, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, coord, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> geosearch(byte[] key, byte[] member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<GeoRadiusResponse> geosearch(byte[] key, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<GeoRadiusResponse> geosearch(byte[] key, GeoCoordinate coord, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, coord, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<GeoRadiusResponse> geosearch(byte[] key, byte[] member, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, member, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<GeoRadiusResponse> geosearch(byte[] key, GeoCoordinate coord, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<GeoRadiusResponse> returnValue = this.jedis.geosearch(key, coord, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long geosearchStore(byte[] dest, byte[] src, GeoCoordinate coord, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, coord, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public long geosearchStore(String dest, String src, GeoCoordinate coord, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, coord, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long geosearchStore(String dest, String src, String member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long geosearchStore(String dest, String src, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long geosearchStore(String dest, String src, GeoCoordinate coord, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, coord, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public long geosearchStore(String dest, String src, String member, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, member, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public long geosearchStore(byte[] dest, byte[] src, byte[] member, double width, double height, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, member, width, height, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var12) {
         call.complete(var12);
         throw var12;
      }
   }

   public long geosearchStore(byte[] dest, byte[] src, GeoCoordinate coord, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, coord, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long geosearchStore(byte[] dest, byte[] src, byte[] member, double radius, GeoUnit unit) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, member, radius, unit);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long geosearchStore(byte[] dest, byte[] src, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearchStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStore(dest, src, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long geosearchStoreStoreDist(String dest, String src, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearchStoreStoreDist");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStoreStoreDist(dest, src, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long geosearchStoreStoreDist(byte[] dest, byte[] src, GeoSearchParam params) {
      RedisCall call = RedisCall.getInstance("geosearchStoreStoreDist");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.geosearchStoreStoreDist(dest, src, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String get(String key) {
      RedisCall call = RedisCall.getInstance("get");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.get(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] get(byte[] key) {
      RedisCall call = RedisCall.getInstance("get");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.get(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Connection getClient() {
      RedisCall call = RedisCall.getInstance("getClient");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Connection returnValue = this.jedis.getClient();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Connection getConnection() {
      RedisCall call = RedisCall.getInstance("getConnection");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Connection returnValue = this.jedis.getConnection();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public int getDB() {
      RedisCall call = RedisCall.getInstance("getDB");
      call.setClusterIp(this.ip);
      call.start();

      try {
         int returnValue = this.jedis.getDB();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] getDel(byte[] key) {
      RedisCall call = RedisCall.getInstance("getDel");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.getDel(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String getDel(String key) {
      RedisCall call = RedisCall.getInstance("getDel");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.getDel(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] getEx(byte[] key, GetExParams params) {
      RedisCall call = RedisCall.getInstance("getEx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.getEx(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String getEx(String key, GetExParams params) {
      RedisCall call = RedisCall.getInstance("getEx");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.getEx(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] getSet(byte[] key, byte[] value) {
      RedisCall call = RedisCall.getInstance("getSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.getSet(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String getSet(String key, String value) {
      RedisCall call = RedisCall.getInstance("getSet");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.getSet(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public boolean getbit(byte[] key, long offset) {
      RedisCall call = RedisCall.getInstance("getbit");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.getbit(key, offset);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean getbit(String key, long offset) {
      RedisCall call = RedisCall.getInstance("getbit");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.getbit(key, offset);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] getrange(byte[] key, long startOffset, long endOffset) {
      RedisCall call = RedisCall.getInstance("getrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.getrange(key, startOffset, endOffset);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String getrange(String key, long startOffset, long endOffset) {
      RedisCall call = RedisCall.getInstance("getrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.getrange(key, startOffset, endOffset);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long hdel(byte[] key, byte[]... fields) {
      RedisCall call = RedisCall.getInstance("hdel");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hdel(key, fields);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long hdel(String key, String... fields) {
      RedisCall call = RedisCall.getInstance("hdel");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hdel(key, fields);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean hexists(byte[] key, byte[] field) {
      RedisCall call = RedisCall.getInstance("hexists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.hexists(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public boolean hexists(String key, String field) {
      RedisCall call = RedisCall.getInstance("hexists");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.hexists(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String hget(String key, String field) {
      RedisCall call = RedisCall.getInstance("hget");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.hget(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] hget(byte[] key, byte[] field) {
      RedisCall call = RedisCall.getInstance("hget");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.hget(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Map<byte[], byte[]> hgetAll(byte[] key) {
      RedisCall call = RedisCall.getInstance("hgetAll");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<byte[], byte[]> returnValue = this.jedis.hgetAll(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Map<String, String> hgetAll(String key) {
      RedisCall call = RedisCall.getInstance("hgetAll");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Map<String, String> returnValue = this.jedis.hgetAll(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long hincrBy(String key, String field, long value) {
      RedisCall call = RedisCall.getInstance("hincrBy");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hincrBy(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long hincrBy(byte[] key, byte[] field, long value) {
      RedisCall call = RedisCall.getInstance("hincrBy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hincrBy(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public double hincrByFloat(String key, String field, double value) {
      RedisCall call = RedisCall.getInstance("hincrByFloat");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         double returnValue = this.jedis.hincrByFloat(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public double hincrByFloat(byte[] key, byte[] field, double value) {
      RedisCall call = RedisCall.getInstance("hincrByFloat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         double returnValue = this.jedis.hincrByFloat(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Set<String> hkeys(String key) {
      RedisCall call = RedisCall.getInstance("hkeys");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Set<String> returnValue = this.jedis.hkeys(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> hkeys(byte[] key) {
      RedisCall call = RedisCall.getInstance("hkeys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.hkeys(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long hlen(String key) {
      RedisCall call = RedisCall.getInstance("hlen");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long hlen(byte[] key) {
      RedisCall call = RedisCall.getInstance("hlen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<String> hmget(String key, String... fields) {
      RedisCall call = RedisCall.getInstance("hmget");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.hmget(key, fields);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> hmget(byte[] key, byte[]... fields) {
      RedisCall call = RedisCall.getInstance("hmget");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.hmget(key, fields);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String hmset(String key, Map<String, String> hash) {
      RedisCall call = RedisCall.getInstance("hmset");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.hmset(key, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String hmset(byte[] key, Map<byte[], byte[]> hash) {
      RedisCall call = RedisCall.getInstance("hmset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.hmset(key, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String hrandfield(String key) {
      RedisCall call = RedisCall.getInstance("hrandfield");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.hrandfield(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> hrandfield(String key, long count) {
      RedisCall call = RedisCall.getInstance("hrandfield");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.hrandfield(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] hrandfield(byte[] key) {
      RedisCall call = RedisCall.getInstance("hrandfield");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.hrandfield(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> hrandfield(byte[] key, long count) {
      RedisCall call = RedisCall.getInstance("hrandfield");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.hrandfield(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Map<String, String> hrandfieldWithValues(String key, long count) {
      RedisCall call = RedisCall.getInstance("hrandfieldWithValues");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Map<String, String> returnValue = this.jedis.hrandfieldWithValues(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Map<byte[], byte[]> hrandfieldWithValues(byte[] key, long count) {
      RedisCall call = RedisCall.getInstance("hrandfieldWithValues");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<byte[], byte[]> returnValue = this.jedis.hrandfieldWithValues(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<Entry<String, String>> hscan(String key, String cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("hscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<Entry<String, String>> returnValue = this.jedis.hscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<Entry<byte[], byte[]>> hscan(byte[] key, byte[] cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("hscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<Entry<byte[], byte[]>> returnValue = this.jedis.hscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<Entry<byte[], byte[]>> hscan(byte[] key, byte[] cursor) {
      RedisCall call = RedisCall.getInstance("hscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<Entry<byte[], byte[]>> returnValue = this.jedis.hscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<Entry<String, String>> hscan(String key, String cursor) {
      RedisCall call = RedisCall.getInstance("hscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<Entry<String, String>> returnValue = this.jedis.hscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long hset(String key, Map<String, String> hash) {
      RedisCall call = RedisCall.getInstance("hset");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hset(key, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long hset(byte[] key, byte[] field, byte[] value) {
      RedisCall call = RedisCall.getInstance("hset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hset(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long hset(String key, String field, String value) {
      RedisCall call = RedisCall.getInstance("hset");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hset(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long hset(byte[] key, Map<byte[], byte[]> hash) {
      RedisCall call = RedisCall.getInstance("hset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hset(key, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long hsetnx(byte[] key, byte[] field, byte[] value) {
      RedisCall call = RedisCall.getInstance("hsetnx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hsetnx(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long hsetnx(String key, String field, String value) {
      RedisCall call = RedisCall.getInstance("hsetnx");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hsetnx(key, field, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long hstrlen(String key, String field) {
      RedisCall call = RedisCall.getInstance("hstrlen");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.hstrlen(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long hstrlen(byte[] key, byte[] field) {
      RedisCall call = RedisCall.getInstance("hstrlen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.hstrlen(key, field);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> hvals(String key) {
      RedisCall call = RedisCall.getInstance("hvals");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.hvals(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> hvals(byte[] key) {
      RedisCall call = RedisCall.getInstance("hvals");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.hvals(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long incr(byte[] key) {
      RedisCall call = RedisCall.getInstance("incr");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.incr(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long incr(String key) {
      RedisCall call = RedisCall.getInstance("incr");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.incr(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long incrBy(byte[] key, long increment) {
      RedisCall call = RedisCall.getInstance("incrBy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.incrBy(key, increment);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long incrBy(String key, long increment) {
      RedisCall call = RedisCall.getInstance("incrBy");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.incrBy(key, increment);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public double incrByFloat(byte[] key, double increment) {
      RedisCall call = RedisCall.getInstance("incrByFloat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         double returnValue = this.jedis.incrByFloat(key, increment);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public double incrByFloat(String key, double increment) {
      RedisCall call = RedisCall.getInstance("incrByFloat");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         double returnValue = this.jedis.incrByFloat(key, increment);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String info() {
      RedisCall call = RedisCall.getInstance("info");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.info();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String info(String section) {
      RedisCall call = RedisCall.getInstance("info");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.info(section);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public boolean isBroken() {
      RedisCall call = RedisCall.getInstance("isBroken");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.isBroken();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Set<byte[]> keys(byte[] pattern) {
      RedisCall call = RedisCall.getInstance("keys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.keys(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<String> keys(String pattern) {
      RedisCall call = RedisCall.getInstance("keys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<String> returnValue = this.jedis.keys(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long lastsave() {
      RedisCall call = RedisCall.getInstance("lastsave");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.lastsave();
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String latencyDoctor() {
      RedisCall call = RedisCall.getInstance("latencyDoctor");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.latencyDoctor();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public LCSMatchResult lcs(String keyA, String keyB, LCSParams params) {
      RedisCall call = RedisCall.getInstance("lcs");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.lcs(keyA, keyB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public LCSMatchResult lcs(byte[] keyA, byte[] keyB, LCSParams params) {
      RedisCall call = RedisCall.getInstance("lcs");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.lcs(keyA, keyB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String lindex(String key, long index) {
      RedisCall call = RedisCall.getInstance("lindex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.lindex(key, index);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] lindex(byte[] key, long index) {
      RedisCall call = RedisCall.getInstance("lindex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.lindex(key, index);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long linsert(String key, ListPosition where, String pivot, String value) {
      RedisCall call = RedisCall.getInstance("linsert");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.linsert(key, where, pivot, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long linsert(byte[] key, ListPosition where, byte[] pivot, byte[] value) {
      RedisCall call = RedisCall.getInstance("linsert");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.linsert(key, where, pivot, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long llen(String key) {
      RedisCall call = RedisCall.getInstance("llen");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.llen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long llen(byte[] key) {
      RedisCall call = RedisCall.getInstance("llen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.llen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String lmove(String srcKey, String dstKey, ListDirection from, ListDirection to) {
      RedisCall call = RedisCall.getInstance("lmove");
      call.setClusterIp(this.ip);
      call.setKey(dstKey);
      call.start();

      try {
         String returnValue = this.jedis.lmove(srcKey, dstKey, from, to);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public byte[] lmove(byte[] srcKey, byte[] dstKey, ListDirection from, ListDirection to) {
      RedisCall call = RedisCall.getInstance("lmove");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.lmove(srcKey, dstKey, from, to);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyValue<byte[], List<byte[]>> lmpop(ListDirection direction, int count, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("lmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<byte[]>> returnValue = this.jedis.lmpop(direction, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyValue<String, List<String>> lmpop(ListDirection direction, int count, String... keys) {
      RedisCall call = RedisCall.getInstance("lmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<String>> returnValue = this.jedis.lmpop(direction, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyValue<byte[], List<byte[]>> lmpop(ListDirection direction, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("lmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<byte[]>> returnValue = this.jedis.lmpop(direction, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<String, List<String>> lmpop(ListDirection direction, String... keys) {
      RedisCall call = RedisCall.getInstance("lmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<String>> returnValue = this.jedis.lmpop(direction, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String lolwut() {
      RedisCall call = RedisCall.getInstance("lolwut");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.lolwut();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String lolwut(LolwutParams lolwutParams) {
      RedisCall call = RedisCall.getInstance("lolwut");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.lolwut(lolwutParams);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String lpop(String key) {
      RedisCall call = RedisCall.getInstance("lpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.lpop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> lpop(String key, int count) {
      RedisCall call = RedisCall.getInstance("lpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.lpop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> lpop(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("lpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.lpop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] lpop(byte[] key) {
      RedisCall call = RedisCall.getInstance("lpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.lpop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long lpos(String key, String element, LPosParams params) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.lpos(key, element, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Long> lpos(String key, String element, LPosParams params, long count) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Long> returnValue = this.jedis.lpos(key, element, params, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Long lpos(String key, String element) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.lpos(key, element);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Long lpos(byte[] key, byte[] element) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.lpos(key, element);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Long> lpos(byte[] key, byte[] element, LPosParams params, long count) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Long> returnValue = this.jedis.lpos(key, element, params, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Long lpos(byte[] key, byte[] element, LPosParams params) {
      RedisCall call = RedisCall.getInstance("lpos");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.lpos(key, element, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long lpush(String key, String... strings) {
      RedisCall call = RedisCall.getInstance("lpush");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.lpush(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long lpush(byte[] key, byte[]... strings) {
      RedisCall call = RedisCall.getInstance("lpush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.lpush(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long lpushx(String key, String... strings) {
      RedisCall call = RedisCall.getInstance("lpushx");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.lpushx(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long lpushx(byte[] key, byte[]... strings) {
      RedisCall call = RedisCall.getInstance("lpushx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.lpushx(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> lrange(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("lrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.lrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> lrange(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("lrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.lrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long lrem(String key, long count, String value) {
      RedisCall call = RedisCall.getInstance("lrem");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.lrem(key, count, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long lrem(byte[] key, long count, byte[] value) {
      RedisCall call = RedisCall.getInstance("lrem");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.lrem(key, count, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String lset(byte[] key, long index, byte[] value) {
      RedisCall call = RedisCall.getInstance("lset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.lset(key, index, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String lset(String key, long index, String value) {
      RedisCall call = RedisCall.getInstance("lset");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.lset(key, index, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String ltrim(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("ltrim");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.ltrim(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String ltrim(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("ltrim");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.ltrim(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String memoryDoctor() {
      RedisCall call = RedisCall.getInstance("memoryDoctor");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.memoryDoctor();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] memoryDoctorBinary() {
      RedisCall call = RedisCall.getInstance("memoryDoctorBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.memoryDoctorBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String memoryPurge() {
      RedisCall call = RedisCall.getInstance("memoryPurge");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.memoryPurge();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Map<String, Object> memoryStats() {
      RedisCall call = RedisCall.getInstance("memoryStats");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<String, Object> returnValue = this.jedis.memoryStats();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Long memoryUsage(byte[] key, int samples) {
      RedisCall call = RedisCall.getInstance("memoryUsage");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.memoryUsage(key, samples);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Long memoryUsage(String key) {
      RedisCall call = RedisCall.getInstance("memoryUsage");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.memoryUsage(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long memoryUsage(String key, int samples) {
      RedisCall call = RedisCall.getInstance("memoryUsage");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.memoryUsage(key, samples);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Long memoryUsage(byte[] key) {
      RedisCall call = RedisCall.getInstance("memoryUsage");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.memoryUsage(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> mget(String... keys) {
      RedisCall call = RedisCall.getInstance("mget");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         List<String> returnValue = this.jedis.mget(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> mget(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("mget");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.mget(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String migrate(String host, int port, int destinationDB, int timeout, MigrateParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, destinationDB, timeout, params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public String migrate(String host, int port, int timeout, MigrateParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, timeout, params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String migrate(String host, int port, byte[] key, int timeout) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, key, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String migrate(String host, int port, String key, int destinationDb, int timeout) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, key, destinationDb, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String migrate(String host, int port, String key, int timeout) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, key, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String migrate(String host, int port, int timeout, MigrateParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, timeout, params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String migrate(String host, int port, int destinationDB, int timeout, MigrateParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, destinationDB, timeout, params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public String migrate(String host, int port, byte[] key, int destinationDb, int timeout) {
      RedisCall call = RedisCall.getInstance("migrate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.migrate(host, port, key, destinationDb, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Module> moduleList() {
      RedisCall call = RedisCall.getInstance("moduleList");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Module> returnValue = this.jedis.moduleList();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String moduleLoad(String path) {
      RedisCall call = RedisCall.getInstance("moduleLoad");
      call.setClusterIp(this.ip);
      call.setKey(path);
      call.start();

      try {
         String returnValue = this.jedis.moduleLoad(path);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String moduleLoad(String path, String... args) {
      RedisCall call = RedisCall.getInstance("moduleLoad");
      call.setClusterIp(this.ip);
      call.setKey(path);
      call.start();

      try {
         String returnValue = this.jedis.moduleLoad(path, args);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String moduleLoadEx(String path, ModuleLoadExParams params) {
      RedisCall call = RedisCall.getInstance("moduleLoadEx");
      call.setClusterIp(this.ip);
      call.setKey(path);
      call.start();

      try {
         String returnValue = this.jedis.moduleLoadEx(path, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String moduleUnload(String name) {
      RedisCall call = RedisCall.getInstance("moduleUnload");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.moduleUnload(name);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public void monitor(JedisMonitor jedisMonitor) {
      RedisCall call = RedisCall.getInstance("monitor");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.monitor(jedisMonitor);
         call.complete();
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long move(String key, int dbIndex) {
      RedisCall call = RedisCall.getInstance("move");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.move(key, dbIndex);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long move(byte[] key, int dbIndex) {
      RedisCall call = RedisCall.getInstance("move");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.move(key, dbIndex);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String mset(String... keysvalues) {
      RedisCall call = RedisCall.getInstance("mset");
      call.setClusterIp(this.ip);
      call.setKey(keysvalues);
      call.start();

      try {
         String returnValue = this.jedis.mset(keysvalues);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String mset(byte[]... keysvalues) {
      RedisCall call = RedisCall.getInstance("mset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.mset(keysvalues);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long msetnx(byte[]... keysvalues) {
      RedisCall call = RedisCall.getInstance("msetnx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.msetnx(keysvalues);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long msetnx(String... keysvalues) {
      RedisCall call = RedisCall.getInstance("msetnx");
      call.setClusterIp(this.ip);
      call.setKey(keysvalues);
      call.start();

      try {
         long returnValue = this.jedis.msetnx(keysvalues);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Transaction multi() {
      RedisCall call = RedisCall.getInstance("multi");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Transaction returnValue = this.jedis.multi();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] objectEncoding(byte[] key) {
      RedisCall call = RedisCall.getInstance("objectEncoding");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.objectEncoding(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String objectEncoding(String key) {
      RedisCall call = RedisCall.getInstance("objectEncoding");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.objectEncoding(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long objectFreq(byte[] key) {
      RedisCall call = RedisCall.getInstance("objectFreq");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.objectFreq(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long objectFreq(String key) {
      RedisCall call = RedisCall.getInstance("objectFreq");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.objectFreq(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> objectHelp() {
      RedisCall call = RedisCall.getInstance("objectHelp");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.objectHelp();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<byte[]> objectHelpBinary() {
      RedisCall call = RedisCall.getInstance("objectHelpBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.objectHelpBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Long objectIdletime(byte[] key) {
      RedisCall call = RedisCall.getInstance("objectIdletime");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.objectIdletime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long objectIdletime(String key) {
      RedisCall call = RedisCall.getInstance("objectIdletime");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.objectIdletime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long objectRefcount(String key) {
      RedisCall call = RedisCall.getInstance("objectRefcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.objectRefcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long objectRefcount(byte[] key) {
      RedisCall call = RedisCall.getInstance("objectRefcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.objectRefcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long persist(byte[] key) {
      RedisCall call = RedisCall.getInstance("persist");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.persist(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long persist(String key) {
      RedisCall call = RedisCall.getInstance("persist");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.persist(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pexpire(byte[] key, long milliseconds) {
      RedisCall call = RedisCall.getInstance("pexpire");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pexpire(key, milliseconds);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long pexpire(String key, long milliseconds) {
      RedisCall call = RedisCall.getInstance("pexpire");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pexpire(key, milliseconds);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long pexpire(byte[] key, long milliseconds, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("pexpire");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pexpire(key, milliseconds, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long pexpire(String key, long milliseconds, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("pexpire");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pexpire(key, milliseconds, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long pexpireAt(String key, long millisecondsTimestamp, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("pexpireAt");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pexpireAt(key, millisecondsTimestamp, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long pexpireAt(String key, long millisecondsTimestamp) {
      RedisCall call = RedisCall.getInstance("pexpireAt");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pexpireAt(key, millisecondsTimestamp);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long pexpireAt(byte[] key, long millisecondsTimestamp) {
      RedisCall call = RedisCall.getInstance("pexpireAt");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pexpireAt(key, millisecondsTimestamp);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long pexpireAt(byte[] key, long millisecondsTimestamp, ExpiryOption expiryOption) {
      RedisCall call = RedisCall.getInstance("pexpireAt");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pexpireAt(key, millisecondsTimestamp, expiryOption);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long pexpireTime(byte[] key) {
      RedisCall call = RedisCall.getInstance("pexpireTime");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pexpireTime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pexpireTime(String key) {
      RedisCall call = RedisCall.getInstance("pexpireTime");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pexpireTime(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pfadd(String key, String... elements) {
      RedisCall call = RedisCall.getInstance("pfadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pfadd(key, elements);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long pfadd(byte[] key, byte[]... elements) {
      RedisCall call = RedisCall.getInstance("pfadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pfadd(key, elements);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long pfcount(byte[] key) {
      RedisCall call = RedisCall.getInstance("pfcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pfcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pfcount(String key) {
      RedisCall call = RedisCall.getInstance("pfcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pfcount(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pfcount(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("pfcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pfcount(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pfcount(String... keys) {
      RedisCall call = RedisCall.getInstance("pfcount");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.pfcount(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String pfmerge(String destkey, String... sourcekeys) {
      RedisCall call = RedisCall.getInstance("pfmerge");
      call.setClusterIp(this.ip);
      call.setKey(destkey);
      call.start();

      try {
         String returnValue = this.jedis.pfmerge(destkey, sourcekeys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String pfmerge(byte[] destkey, byte[]... sourcekeys) {
      RedisCall call = RedisCall.getInstance("pfmerge");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.pfmerge(destkey, sourcekeys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String ping(String message) {
      RedisCall call = RedisCall.getInstance("ping");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.ping(message);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String ping() {
      RedisCall call = RedisCall.getInstance("ping");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.ping();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] ping(byte[] message) {
      RedisCall call = RedisCall.getInstance("ping");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.ping(message);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Pipeline pipelined() {
      RedisCall call = RedisCall.getInstance("pipelined");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Pipeline returnValue = this.jedis.pipelined();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String psetex(String key, long milliseconds, String value) {
      RedisCall call = RedisCall.getInstance("psetex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.psetex(key, milliseconds, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String psetex(byte[] key, long milliseconds, byte[] value) {
      RedisCall call = RedisCall.getInstance("psetex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.psetex(key, milliseconds, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public void psubscribe(BinaryJedisPubSub jedisPubSub, byte[]... patterns) {
      RedisCall call = RedisCall.getInstance("psubscribe");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.psubscribe(jedisPubSub, patterns);
         call.complete();
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public void psubscribe(JedisPubSub jedisPubSub, String... patterns) {
      RedisCall call = RedisCall.getInstance("psubscribe");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.psubscribe(jedisPubSub, patterns);
         call.complete();
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pttl(byte[] key) {
      RedisCall call = RedisCall.getInstance("pttl");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.pttl(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long pttl(String key) {
      RedisCall call = RedisCall.getInstance("pttl");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.pttl(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long publish(String channel, String message) {
      RedisCall call = RedisCall.getInstance("publish");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.publish(channel, message);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long publish(byte[] channel, byte[] message) {
      RedisCall call = RedisCall.getInstance("publish");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.publish(channel, message);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> pubsubChannels() {
      RedisCall call = RedisCall.getInstance("pubsubChannels");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.pubsubChannels();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<String> pubsubChannels(String pattern) {
      RedisCall call = RedisCall.getInstance("pubsubChannels");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.pubsubChannels(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long pubsubNumPat() {
      RedisCall call = RedisCall.getInstance("pubsubNumPat");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.pubsubNumPat();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Map<String, Long> pubsubNumSub(String... channels) {
      RedisCall call = RedisCall.getInstance("pubsubNumSub");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<String, Long> returnValue = this.jedis.pubsubNumSub(channels);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String quit() {
      RedisCall call = RedisCall.getInstance("quit");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.quit();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] randomBinaryKey() {
      RedisCall call = RedisCall.getInstance("randomBinaryKey");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.randomBinaryKey();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String randomKey() {
      RedisCall call = RedisCall.getInstance("randomKey");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.randomKey();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String readonly() {
      RedisCall call = RedisCall.getInstance("readonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.readonly();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String readwrite() {
      RedisCall call = RedisCall.getInstance("readwrite");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.readwrite();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String rename(String oldkey, String newkey) {
      RedisCall call = RedisCall.getInstance("rename");
      call.setClusterIp(this.ip);
      call.setKey(newkey);
      call.start();

      try {
         String returnValue = this.jedis.rename(oldkey, newkey);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String rename(byte[] oldkey, byte[] newkey) {
      RedisCall call = RedisCall.getInstance("rename");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.rename(oldkey, newkey);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long renamenx(String oldkey, String newkey) {
      RedisCall call = RedisCall.getInstance("renamenx");
      call.setClusterIp(this.ip);
      call.setKey(newkey);
      call.start();

      try {
         long returnValue = this.jedis.renamenx(oldkey, newkey);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long renamenx(byte[] oldkey, byte[] newkey) {
      RedisCall call = RedisCall.getInstance("renamenx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.renamenx(oldkey, newkey);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String replicaof(String host, int port) {
      RedisCall call = RedisCall.getInstance("replicaof");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.replicaof(host, port);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String replicaofNoOne() {
      RedisCall call = RedisCall.getInstance("replicaofNoOne");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.replicaofNoOne();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String restore(String key, long ttl, byte[] serializedValue) {
      RedisCall call = RedisCall.getInstance("restore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.restore(key, ttl, serializedValue);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String restore(byte[] key, long ttl, byte[] serializedValue) {
      RedisCall call = RedisCall.getInstance("restore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.restore(key, ttl, serializedValue);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String restore(String key, long ttl, byte[] serializedValue, RestoreParams params) {
      RedisCall call = RedisCall.getInstance("restore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.restore(key, ttl, serializedValue, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public String restore(byte[] key, long ttl, byte[] serializedValue, RestoreParams params) {
      RedisCall call = RedisCall.getInstance("restore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.restore(key, ttl, serializedValue, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Object> role() {
      RedisCall call = RedisCall.getInstance("role");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.role();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Object> roleBinary() {
      RedisCall call = RedisCall.getInstance("roleBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.roleBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String rpop(String key) {
      RedisCall call = RedisCall.getInstance("rpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.rpop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> rpop(String key, int count) {
      RedisCall call = RedisCall.getInstance("rpop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.rpop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] rpop(byte[] key) {
      RedisCall call = RedisCall.getInstance("rpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.rpop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> rpop(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("rpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.rpop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String rpoplpush(String srckey, String dstkey) {
      RedisCall call = RedisCall.getInstance("rpoplpush");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         String returnValue = this.jedis.rpoplpush(srckey, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public byte[] rpoplpush(byte[] srckey, byte[] dstkey) {
      RedisCall call = RedisCall.getInstance("rpoplpush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.rpoplpush(srckey, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long rpush(byte[] key, byte[]... strings) {
      RedisCall call = RedisCall.getInstance("rpush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.rpush(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long rpush(String key, String... strings) {
      RedisCall call = RedisCall.getInstance("rpush");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.rpush(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long rpushx(String key, String... strings) {
      RedisCall call = RedisCall.getInstance("rpushx");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.rpushx(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long rpushx(byte[] key, byte[]... strings) {
      RedisCall call = RedisCall.getInstance("rpushx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.rpushx(key, strings);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sadd(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("sadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sadd(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sadd(String key, String... members) {
      RedisCall call = RedisCall.getInstance("sadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.sadd(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String save() {
      RedisCall call = RedisCall.getInstance("save");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.save();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public ScanResult<byte[]> scan(byte[] cursor) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<byte[]> returnValue = this.jedis.scan(cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public ScanResult<String> scan(String cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<String> returnValue = this.jedis.scan(cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<String> scan(String cursor) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<String> returnValue = this.jedis.scan(cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public ScanResult<String> scan(String cursor, ScanParams params, String type) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<String> returnValue = this.jedis.scan(cursor, params, type);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<byte[]> scan(byte[] cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<byte[]> returnValue = this.jedis.scan(cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<byte[]> scan(byte[] cursor, ScanParams params, byte[] type) {
      RedisCall call = RedisCall.getInstance("scan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<byte[]> returnValue = this.jedis.scan(cursor, params, type);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long scard(byte[] key) {
      RedisCall call = RedisCall.getInstance("scard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.scard(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long scard(String key) {
      RedisCall call = RedisCall.getInstance("scard");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.scard(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Boolean scriptExists(byte[] sha1) {
      RedisCall call = RedisCall.getInstance("scriptExists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Boolean returnValue = this.jedis.scriptExists(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Boolean> scriptExists(String... sha1) {
      RedisCall call = RedisCall.getInstance("scriptExists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Boolean> returnValue = this.jedis.scriptExists(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Boolean scriptExists(String sha1) {
      RedisCall call = RedisCall.getInstance("scriptExists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Boolean returnValue = this.jedis.scriptExists(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Boolean> scriptExists(byte[]... sha1) {
      RedisCall call = RedisCall.getInstance("scriptExists");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Boolean> returnValue = this.jedis.scriptExists(sha1);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String scriptFlush() {
      RedisCall call = RedisCall.getInstance("scriptFlush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.scriptFlush();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String scriptFlush(FlushMode flushMode) {
      RedisCall call = RedisCall.getInstance("scriptFlush");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.scriptFlush(flushMode);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String scriptKill() {
      RedisCall call = RedisCall.getInstance("scriptKill");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.scriptKill();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public byte[] scriptLoad(byte[] script) {
      RedisCall call = RedisCall.getInstance("scriptLoad");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.scriptLoad(script);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String scriptLoad(String script) {
      RedisCall call = RedisCall.getInstance("scriptLoad");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.scriptLoad(script);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<String> sdiff(String... keys) {
      RedisCall call = RedisCall.getInstance("sdiff");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.sdiff(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> sdiff(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sdiff");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.sdiff(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long sdiffstore(byte[] dstkey, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sdiffstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sdiffstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sdiffstore(String dstkey, String... keys) {
      RedisCall call = RedisCall.getInstance("sdiffstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.sdiffstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String select(int index) {
      RedisCall call = RedisCall.getInstance("select");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.select(index);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object sendBlockingCommand(ProtocolCommand cmd, byte[]... args) {
      RedisCall call = RedisCall.getInstance("sendBlockingCommand");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.sendBlockingCommand(cmd, args);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object sendBlockingCommand(ProtocolCommand cmd, String... args) {
      RedisCall call = RedisCall.getInstance("sendBlockingCommand");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.sendBlockingCommand(cmd, args);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object sendCommand(ProtocolCommand cmd, byte[]... args) {
      RedisCall call = RedisCall.getInstance("sendCommand");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.sendCommand(cmd, args);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object sendCommand(ProtocolCommand cmd, String... args) {
      RedisCall call = RedisCall.getInstance("sendCommand");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.sendCommand(cmd, args);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object sendCommand(ProtocolCommand cmd) {
      RedisCall call = RedisCall.getInstance("sendCommand");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.sendCommand(cmd);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String sentinelFailover(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelFailover");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.sentinelFailover(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> sentinelGetMasterAddrByName(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelGetMasterAddrByName");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.sentinelGetMasterAddrByName(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Map<String, String> sentinelMaster(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelMaster");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Map<String, String> returnValue = this.jedis.sentinelMaster(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Map<String, String>> sentinelMasters() {
      RedisCall call = RedisCall.getInstance("sentinelMasters");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Map<String, String>> returnValue = this.jedis.sentinelMasters();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String sentinelMonitor(String masterName, String ip, int port, int quorum) {
      RedisCall call = RedisCall.getInstance("sentinelMonitor");
      call.setClusterIp(ip);
      call.start();

      try {
         String returnValue = this.jedis.sentinelMonitor(masterName, ip, port, quorum);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String sentinelMyId() {
      RedisCall call = RedisCall.getInstance("sentinelMyId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.sentinelMyId();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public String sentinelRemove(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelRemove");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.sentinelRemove(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Map<String, String>> sentinelReplicas(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelReplicas");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Map<String, String>> returnValue = this.jedis.sentinelReplicas(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Long sentinelReset(String pattern) {
      RedisCall call = RedisCall.getInstance("sentinelReset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.sentinelReset(pattern);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Map<String, String>> sentinelSentinels(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelSentinels");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Map<String, String>> returnValue = this.jedis.sentinelSentinels(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String sentinelSet(String masterName, Map<String, String> parameterMap) {
      RedisCall call = RedisCall.getInstance("sentinelSet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.sentinelSet(masterName, parameterMap);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Map<String, String>> sentinelSlaves(String masterName) {
      RedisCall call = RedisCall.getInstance("sentinelSlaves");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Map<String, String>> returnValue = this.jedis.sentinelSlaves(masterName);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String set(String key, String value, SetParams params) {
      RedisCall call = RedisCall.getInstance("set");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.set(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String set(String key, String value) {
      RedisCall call = RedisCall.getInstance("set");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.set(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String set(byte[] key, byte[] value, SetParams params) {
      RedisCall call = RedisCall.getInstance("set");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.set(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String set(byte[] key, byte[] value) {
      RedisCall call = RedisCall.getInstance("set");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.set(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String setGet(String key, String value, SetParams params) {
      RedisCall call = RedisCall.getInstance("setGet");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.setGet(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] setGet(byte[] key, byte[] value, SetParams params) {
      RedisCall call = RedisCall.getInstance("setGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.setGet(key, value, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean setbit(byte[] key, long offset, boolean value) {
      RedisCall call = RedisCall.getInstance("setbit");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.setbit(key, offset, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public boolean setbit(String key, long offset, boolean value) {
      RedisCall call = RedisCall.getInstance("setbit");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.setbit(key, offset, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String setex(byte[] key, long seconds, byte[] value) {
      RedisCall call = RedisCall.getInstance("setex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.setex(key, seconds, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String setex(String key, long seconds, String value) {
      RedisCall call = RedisCall.getInstance("setex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.setex(key, seconds, value);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long setnx(byte[] key, byte[] value) {
      RedisCall call = RedisCall.getInstance("setnx");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.setnx(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long setnx(String key, String value) {
      RedisCall call = RedisCall.getInstance("setnx");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.setnx(key, value);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long setrange(String key, long offset, String value) {
      RedisCall call = RedisCall.getInstance("setrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.setrange(key, offset, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long setrange(byte[] key, long offset, byte[] value) {
      RedisCall call = RedisCall.getInstance("setrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.setrange(key, offset, value);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public void shutdown() {
      RedisCall call = RedisCall.getInstance("shutdown");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.shutdown();
         call.complete();
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public void shutdown(SaveMode saveMode) {
      RedisCall call = RedisCall.getInstance("shutdown");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.shutdown(saveMode);
         call.complete();
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public void shutdown(ShutdownParams shutdownParams) {
      RedisCall call = RedisCall.getInstance("shutdown");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.shutdown(shutdownParams);
         call.complete();
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String shutdownAbort() {
      RedisCall call = RedisCall.getInstance("shutdownAbort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.shutdownAbort();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Set<String> sinter(String... keys) {
      RedisCall call = RedisCall.getInstance("sinter");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.sinter(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> sinter(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sinter");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.sinter(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long sintercard(String... keys) {
      RedisCall call = RedisCall.getInstance("sintercard");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.sintercard(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long sintercard(int limit, String... keys) {
      RedisCall call = RedisCall.getInstance("sintercard");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.sintercard(limit, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sintercard(int limit, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sintercard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sintercard(limit, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sintercard(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sintercard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sintercard(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long sinterstore(byte[] dstkey, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sinterstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sinterstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sinterstore(String dstkey, String... keys) {
      RedisCall call = RedisCall.getInstance("sinterstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.sinterstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean sismember(String key, String member) {
      RedisCall call = RedisCall.getInstance("sismember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.sismember(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public boolean sismember(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("sismember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.sismember(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String slaveof(String host, int port) {
      RedisCall call = RedisCall.getInstance("slaveof");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.slaveof(host, port);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String slaveofNoOne() {
      RedisCall call = RedisCall.getInstance("slaveofNoOne");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.slaveofNoOne();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Slowlog> slowlogGet() {
      RedisCall call = RedisCall.getInstance("slowlogGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Slowlog> returnValue = this.jedis.slowlogGet();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Slowlog> slowlogGet(long entries) {
      RedisCall call = RedisCall.getInstance("slowlogGet");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Slowlog> returnValue = this.jedis.slowlogGet(entries);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Object> slowlogGetBinary() {
      RedisCall call = RedisCall.getInstance("slowlogGetBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.slowlogGetBinary();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public List<Object> slowlogGetBinary(long entries) {
      RedisCall call = RedisCall.getInstance("slowlogGetBinary");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.slowlogGetBinary(entries);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long slowlogLen() {
      RedisCall call = RedisCall.getInstance("slowlogLen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.slowlogLen();
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String slowlogReset() {
      RedisCall call = RedisCall.getInstance("slowlogReset");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.slowlogReset();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public Set<String> smembers(String key) {
      RedisCall call = RedisCall.getInstance("smembers");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Set<String> returnValue = this.jedis.smembers(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> smembers(byte[] key) {
      RedisCall call = RedisCall.getInstance("smembers");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.smembers(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Boolean> smismember(String key, String... members) {
      RedisCall call = RedisCall.getInstance("smismember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Boolean> returnValue = this.jedis.smismember(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Boolean> smismember(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("smismember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Boolean> returnValue = this.jedis.smismember(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long smove(String srckey, String dstkey, String member) {
      RedisCall call = RedisCall.getInstance("smove");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.smove(srckey, dstkey, member);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long smove(byte[] srckey, byte[] dstkey, byte[] member) {
      RedisCall call = RedisCall.getInstance("smove");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.smove(srckey, dstkey, member);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long sort(String key, SortingParams sortingParams, String dstkey) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.sort(key, sortingParams, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long sort(String key, String dstkey) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.sort(key, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> sort(String key) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.sort(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> sort(String key, SortingParams sortingParams) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.sort(key, sortingParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> sort(byte[] key) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.sort(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> sort(byte[] key, SortingParams sortingParams) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.sort(key, sortingParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long sort(byte[] key, SortingParams sortingParams, byte[] dstkey) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sort(key, sortingParams, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long sort(byte[] key, byte[] dstkey) {
      RedisCall call = RedisCall.getInstance("sort");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sort(key, dstkey);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> sortReadonly(String key, SortingParams sortingParams) {
      RedisCall call = RedisCall.getInstance("sortReadonly");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.sortReadonly(key, sortingParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> sortReadonly(byte[] key, SortingParams sortingParams) {
      RedisCall call = RedisCall.getInstance("sortReadonly");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.sortReadonly(key, sortingParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String spop(String key) {
      RedisCall call = RedisCall.getInstance("spop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.spop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> spop(byte[] key, long count) {
      RedisCall call = RedisCall.getInstance("spop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.spop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] spop(byte[] key) {
      RedisCall call = RedisCall.getInstance("spop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.spop(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<String> spop(String key, long count) {
      RedisCall call = RedisCall.getInstance("spop");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Set<String> returnValue = this.jedis.spop(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String srandmember(String key) {
      RedisCall call = RedisCall.getInstance("srandmember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.srandmember(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public byte[] srandmember(byte[] key) {
      RedisCall call = RedisCall.getInstance("srandmember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.srandmember(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> srandmember(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("srandmember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.srandmember(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<String> srandmember(String key, int count) {
      RedisCall call = RedisCall.getInstance("srandmember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.srandmember(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long srem(String key, String... members) {
      RedisCall call = RedisCall.getInstance("srem");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.srem(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long srem(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("srem");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.srem(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<String> sscan(String key, String cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("sscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<String> returnValue = this.jedis.sscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<byte[]> sscan(byte[] key, byte[] cursor) {
      RedisCall call = RedisCall.getInstance("sscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<byte[]> returnValue = this.jedis.sscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<byte[]> sscan(byte[] key, byte[] cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("sscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<byte[]> returnValue = this.jedis.sscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<String> sscan(String key, String cursor) {
      RedisCall call = RedisCall.getInstance("sscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<String> returnValue = this.jedis.sscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public LCSMatchResult strAlgoLCSKeys(byte[] keyA, byte[] keyB, StrAlgoLCSParams params) {
      RedisCall call = RedisCall.getInstance("strAlgoLCSKeys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.strAlgoLCSKeys(keyA, keyB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public LCSMatchResult strAlgoLCSKeys(String keyA, String keyB, StrAlgoLCSParams params) {
      RedisCall call = RedisCall.getInstance("strAlgoLCSKeys");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.strAlgoLCSKeys(keyA, keyB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public LCSMatchResult strAlgoLCSStrings(String strA, String strB, StrAlgoLCSParams params) {
      RedisCall call = RedisCall.getInstance("strAlgoLCSStrings");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.strAlgoLCSStrings(strA, strB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public LCSMatchResult strAlgoLCSStrings(byte[] strA, byte[] strB, StrAlgoLCSParams params) {
      RedisCall call = RedisCall.getInstance("strAlgoLCSStrings");
      call.setClusterIp(this.ip);
      call.start();

      try {
         LCSMatchResult returnValue = this.jedis.strAlgoLCSStrings(strA, strB, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long strlen(byte[] key) {
      RedisCall call = RedisCall.getInstance("strlen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.strlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long strlen(String key) {
      RedisCall call = RedisCall.getInstance("strlen");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.strlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public void subscribe(JedisPubSub jedisPubSub, String... channels) {
      RedisCall call = RedisCall.getInstance("subscribe");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.subscribe(jedisPubSub, channels);
         call.complete();
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public void subscribe(BinaryJedisPubSub jedisPubSub, byte[]... channels) {
      RedisCall call = RedisCall.getInstance("subscribe");
      call.setClusterIp(this.ip);
      call.start();

      try {
         this.jedis.subscribe(jedisPubSub, channels);
         call.complete();
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String substr(String key, int start, int end) {
      RedisCall call = RedisCall.getInstance("substr");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.substr(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] substr(byte[] key, int start, int end) {
      RedisCall call = RedisCall.getInstance("substr");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.substr(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Set<String> sunion(String... keys) {
      RedisCall call = RedisCall.getInstance("sunion");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.sunion(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<byte[]> sunion(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sunion");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.sunion(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long sunionstore(byte[] dstkey, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("sunionstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.sunionstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long sunionstore(String dstkey, String... keys) {
      RedisCall call = RedisCall.getInstance("sunionstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.sunionstore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String swapDB(int index1, int index2) {
      RedisCall call = RedisCall.getInstance("swapDB");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.swapDB(index1, index2);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<String> time() {
      RedisCall call = RedisCall.getInstance("time");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<String> returnValue = this.jedis.time();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public long touch(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("touch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.touch(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long touch(byte[] key) {
      RedisCall call = RedisCall.getInstance("touch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.touch(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long touch(String key) {
      RedisCall call = RedisCall.getInstance("touch");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.touch(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long touch(String... keys) {
      RedisCall call = RedisCall.getInstance("touch");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.touch(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long ttl(String key) {
      RedisCall call = RedisCall.getInstance("ttl");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.ttl(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long ttl(byte[] key) {
      RedisCall call = RedisCall.getInstance("ttl");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.ttl(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String type(byte[] key) {
      RedisCall call = RedisCall.getInstance("type");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.type(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String type(String key) {
      RedisCall call = RedisCall.getInstance("type");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.type(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long unlink(byte[] key) {
      RedisCall call = RedisCall.getInstance("unlink");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.unlink(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long unlink(String... keys) {
      RedisCall call = RedisCall.getInstance("unlink");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.unlink(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long unlink(String key) {
      RedisCall call = RedisCall.getInstance("unlink");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.unlink(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long unlink(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("unlink");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.unlink(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public String unwatch() {
      RedisCall call = RedisCall.getInstance("unwatch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.unwatch();
         call.complete();
         return returnValue;
      } catch (JedisException var3) {
         call.complete(var3);
         throw var3;
      }
   }

   public KeyValue<Long, Long> waitAOF(long numLocal, long numReplicas, long timeout) {
      RedisCall call = RedisCall.getInstance("waitAOF");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<Long, Long> returnValue = this.jedis.waitAOF(numLocal, numReplicas, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long waitReplicas(int replicas, long timeout) {
      RedisCall call = RedisCall.getInstance("waitReplicas");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.waitReplicas(replicas, timeout);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String watch(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("watch");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.watch(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String watch(String... keys) {
      RedisCall call = RedisCall.getInstance("watch");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         String returnValue = this.jedis.watch(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long xack(byte[] key, byte[] group, byte[]... ids) {
      RedisCall call = RedisCall.getInstance("xack");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xack(key, group, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long xack(String key, String group, StreamEntryID... ids) {
      RedisCall call = RedisCall.getInstance("xack");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xack(key, group, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public StreamEntryID xadd(String key, XAddParams params, Map<String, String> hash) {
      RedisCall call = RedisCall.getInstance("xadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamEntryID returnValue = this.jedis.xadd(key, params, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] xadd(byte[] key, XAddParams params, Map<byte[], byte[]> hash) {
      RedisCall call = RedisCall.getInstance("xadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.xadd(key, params, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public StreamEntryID xadd(String key, StreamEntryID id, Map<String, String> hash) {
      RedisCall call = RedisCall.getInstance("xadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamEntryID returnValue = this.jedis.xadd(key, id, hash);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public StreamEntryID xadd(String key, Map<String, String> hash, XAddParams params) {
      RedisCall call = RedisCall.getInstance("xadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamEntryID returnValue = this.jedis.xadd(key, hash, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] xadd(byte[] key, Map<byte[], byte[]> hash, XAddParams params) {
      RedisCall call = RedisCall.getInstance("xadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.xadd(key, hash, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Object> xautoclaim(byte[] key, byte[] groupName, byte[] consumerName, long minIdleTime, byte[] start, XAutoClaimParams params) {
      RedisCall call = RedisCall.getInstance("xautoclaim");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xautoclaim(key, groupName, consumerName, minIdleTime, start, params);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public Entry<StreamEntryID, List<StreamEntry>> xautoclaim(
      String key, String group, String consumerName, long minIdleTime, StreamEntryID start, XAutoClaimParams params
   ) {
      RedisCall call = RedisCall.getInstance("xautoclaim");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Entry<StreamEntryID, List<StreamEntry>> returnValue = this.jedis.xautoclaim(key, group, consumerName, minIdleTime, start, params);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<Object> xautoclaimJustId(byte[] key, byte[] groupName, byte[] consumerName, long minIdleTime, byte[] start, XAutoClaimParams params) {
      RedisCall call = RedisCall.getInstance("xautoclaimJustId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xautoclaimJustId(key, groupName, consumerName, minIdleTime, start, params);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public Entry<StreamEntryID, List<StreamEntryID>> xautoclaimJustId(
      String key, String group, String consumerName, long minIdleTime, StreamEntryID start, XAutoClaimParams params
   ) {
      RedisCall call = RedisCall.getInstance("xautoclaimJustId");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Entry<StreamEntryID, List<StreamEntryID>> returnValue = this.jedis.xautoclaimJustId(key, group, consumerName, minIdleTime, start, params);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<byte[]> xclaim(byte[] key, byte[] group, byte[] consumerName, long minIdleTime, XClaimParams params, byte[]... ids) {
      RedisCall call = RedisCall.getInstance("xclaim");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.xclaim(key, group, consumerName, minIdleTime, params, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<StreamEntry> xclaim(String key, String group, String consumerName, long minIdleTime, XClaimParams params, StreamEntryID... ids) {
      RedisCall call = RedisCall.getInstance("xclaim");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xclaim(key, group, consumerName, minIdleTime, params, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<byte[]> xclaimJustId(byte[] key, byte[] group, byte[] consumerName, long minIdleTime, XClaimParams params, byte[]... ids) {
      RedisCall call = RedisCall.getInstance("xclaimJustId");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.xclaimJustId(key, group, consumerName, minIdleTime, params, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<StreamEntryID> xclaimJustId(String key, String group, String consumerName, long minIdleTime, XClaimParams params, StreamEntryID... ids) {
      RedisCall call = RedisCall.getInstance("xclaimJustId");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntryID> returnValue = this.jedis.xclaimJustId(key, group, consumerName, minIdleTime, params, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public long xdel(String key, StreamEntryID... ids) {
      RedisCall call = RedisCall.getInstance("xdel");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xdel(key, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long xdel(byte[] key, byte[]... ids) {
      RedisCall call = RedisCall.getInstance("xdel");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xdel(key, ids);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String xgroupCreate(byte[] key, byte[] consumer, byte[] id, boolean makeStream) {
      RedisCall call = RedisCall.getInstance("xgroupCreate");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.xgroupCreate(key, consumer, id, makeStream);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public String xgroupCreate(String key, String groupName, StreamEntryID id, boolean makeStream) {
      RedisCall call = RedisCall.getInstance("xgroupCreate");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.xgroupCreate(key, groupName, id, makeStream);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public boolean xgroupCreateConsumer(byte[] key, byte[] groupName, byte[] consumerName) {
      RedisCall call = RedisCall.getInstance("xgroupCreateConsumer");
      call.setClusterIp(this.ip);
      call.start();

      try {
         boolean returnValue = this.jedis.xgroupCreateConsumer(key, groupName, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public boolean xgroupCreateConsumer(String key, String groupName, String consumerName) {
      RedisCall call = RedisCall.getInstance("xgroupCreateConsumer");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         boolean returnValue = this.jedis.xgroupCreateConsumer(key, groupName, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long xgroupDelConsumer(byte[] key, byte[] groupName, byte[] consumerName) {
      RedisCall call = RedisCall.getInstance("xgroupDelConsumer");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xgroupDelConsumer(key, groupName, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long xgroupDelConsumer(String key, String groupName, String consumerName) {
      RedisCall call = RedisCall.getInstance("xgroupDelConsumer");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xgroupDelConsumer(key, groupName, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long xgroupDestroy(byte[] key, byte[] consumer) {
      RedisCall call = RedisCall.getInstance("xgroupDestroy");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xgroupDestroy(key, consumer);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long xgroupDestroy(String key, String groupName) {
      RedisCall call = RedisCall.getInstance("xgroupDestroy");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xgroupDestroy(key, groupName);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String xgroupSetID(String key, String groupName, StreamEntryID id) {
      RedisCall call = RedisCall.getInstance("xgroupSetID");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.xgroupSetID(key, groupName, id);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public String xgroupSetID(byte[] key, byte[] consumer, byte[] id) {
      RedisCall call = RedisCall.getInstance("xgroupSetID");
      call.setClusterIp(this.ip);
      call.start();

      try {
         String returnValue = this.jedis.xgroupSetID(key, consumer, id);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Object> xinfoConsumers(byte[] key, byte[] group) {
      RedisCall call = RedisCall.getInstance("xinfoConsumers");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xinfoConsumers(key, group);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<StreamConsumersInfo> xinfoConsumers(String key, String group) {
      RedisCall call = RedisCall.getInstance("xinfoConsumers");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamConsumersInfo> returnValue = this.jedis.xinfoConsumers(key, group);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Object> xinfoGroup(byte[] key) {
      RedisCall call = RedisCall.getInstance("xinfoGroup");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xinfoGroup(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<StreamGroupInfo> xinfoGroup(String key) {
      RedisCall call = RedisCall.getInstance("xinfoGroup");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamGroupInfo> returnValue = this.jedis.xinfoGroup(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<StreamGroupInfo> xinfoGroups(String key) {
      RedisCall call = RedisCall.getInstance("xinfoGroups");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamGroupInfo> returnValue = this.jedis.xinfoGroups(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Object> xinfoGroups(byte[] key) {
      RedisCall call = RedisCall.getInstance("xinfoGroups");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xinfoGroups(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public StreamInfo xinfoStream(String key) {
      RedisCall call = RedisCall.getInstance("xinfoStream");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamInfo returnValue = this.jedis.xinfoStream(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Object xinfoStream(byte[] key) {
      RedisCall call = RedisCall.getInstance("xinfoStream");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.xinfoStream(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public StreamFullInfo xinfoStreamFull(String key) {
      RedisCall call = RedisCall.getInstance("xinfoStreamFull");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamFullInfo returnValue = this.jedis.xinfoStreamFull(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public StreamFullInfo xinfoStreamFull(String key, int count) {
      RedisCall call = RedisCall.getInstance("xinfoStreamFull");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamFullInfo returnValue = this.jedis.xinfoStreamFull(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object xinfoStreamFull(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("xinfoStreamFull");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.xinfoStreamFull(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object xinfoStreamFull(byte[] key) {
      RedisCall call = RedisCall.getInstance("xinfoStreamFull");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.xinfoStreamFull(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long xlen(byte[] key) {
      RedisCall call = RedisCall.getInstance("xlen");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long xlen(String key) {
      RedisCall call = RedisCall.getInstance("xlen");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xlen(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public StreamPendingSummary xpending(String key, String groupName) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         StreamPendingSummary returnValue = this.jedis.xpending(key, groupName);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Object xpending(byte[] key, byte[] groupName) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Object returnValue = this.jedis.xpending(key, groupName);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<StreamPendingEntry> xpending(String key, String groupName, XPendingParams params) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamPendingEntry> returnValue = this.jedis.xpending(key, groupName, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Object> xpending(byte[] key, byte[] groupName, XPendingParams params) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xpending(key, groupName, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<StreamPendingEntry> xpending(String key, String groupName, StreamEntryID start, StreamEntryID end, int count, String consumerName) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamPendingEntry> returnValue = this.jedis.xpending(key, groupName, start, end, count, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<Object> xpending(byte[] key, byte[] groupName, byte[] start, byte[] end, int count, byte[] consumerName) {
      RedisCall call = RedisCall.getInstance("xpending");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xpending(key, groupName, start, end, count, consumerName);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public List<Object> xrange(byte[] key, byte[] start, byte[] end) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xrange(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<StreamEntry> xrange(String key, String start, String end) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrange(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Object> xrange(byte[] key, byte[] start, byte[] end, int count) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xrange(key, start, end, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<StreamEntry> xrange(String key, StreamEntryID start, StreamEntryID end) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrange(key, start, end);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<StreamEntry> xrange(String key, StreamEntryID start, StreamEntryID end, int count) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrange(key, start, end, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<StreamEntry> xrange(String key, String start, String end, int count) {
      RedisCall call = RedisCall.getInstance("xrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrange(key, start, end, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<Object> xread(XReadParams xReadParams, Entry<byte[], byte[]>... streams) {
      RedisCall call = RedisCall.getInstance("xread");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xread(xReadParams, streams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Entry<String, List<StreamEntry>>> xread(XReadParams xReadParams, Map<String, StreamEntryID> streams) {
      RedisCall call = RedisCall.getInstance("xread");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Entry<String, List<StreamEntry>>> returnValue = this.jedis.xread(xReadParams, streams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Object> xreadGroup(byte[] groupName, byte[] consumer, XReadGroupParams xReadGroupParams, Entry<byte[], byte[]>... streams) {
      RedisCall call = RedisCall.getInstance("xreadGroup");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xreadGroup(groupName, consumer, xReadGroupParams, streams);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<Entry<String, List<StreamEntry>>> xreadGroup(
      String groupName, String consumer, XReadGroupParams xReadGroupParams, Map<String, StreamEntryID> streams
   ) {
      RedisCall call = RedisCall.getInstance("xreadGroup");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Entry<String, List<StreamEntry>>> returnValue = this.jedis.xreadGroup(groupName, consumer, xReadGroupParams, streams);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<Object> xrevrange(byte[] key, byte[] end, byte[] start) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xrevrange(key, end, start);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Object> xrevrange(byte[] key, byte[] end, byte[] start, int count) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Object> returnValue = this.jedis.xrevrange(key, end, start, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<StreamEntry> xrevrange(String key, StreamEntryID end, StreamEntryID start) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrevrange(key, end, start);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<StreamEntry> xrevrange(String key, StreamEntryID end, StreamEntryID start, int count) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrevrange(key, end, start, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<StreamEntry> xrevrange(String key, String end, String start) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrevrange(key, end, start);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<StreamEntry> xrevrange(String key, String end, String start, int count) {
      RedisCall call = RedisCall.getInstance("xrevrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<StreamEntry> returnValue = this.jedis.xrevrange(key, end, start, count);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long xtrim(byte[] key, long maxLen, boolean approximateLength) {
      RedisCall call = RedisCall.getInstance("xtrim");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xtrim(key, maxLen, approximateLength);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long xtrim(byte[] key, XTrimParams params) {
      RedisCall call = RedisCall.getInstance("xtrim");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.xtrim(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long xtrim(String key, long maxLen, boolean approximateLength) {
      RedisCall call = RedisCall.getInstance("xtrim");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xtrim(key, maxLen, approximateLength);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long xtrim(String key, XTrimParams params) {
      RedisCall call = RedisCall.getInstance("xtrim");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.xtrim(key, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zadd(String key, double score, String member, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, score, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zadd(String key, Map<String, Double> scoreMembers, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, scoreMembers, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zadd(String key, Map<String, Double> scoreMembers) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, scoreMembers);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zadd(String key, double score, String member) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, score, member);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long zadd(byte[] key, double score, byte[] member) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, score, member);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long zadd(byte[] key, double score, byte[] member, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, score, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zadd(byte[] key, Map<byte[], Double> scoreMembers, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, scoreMembers, params);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zadd(byte[] key, Map<byte[], Double> scoreMembers) {
      RedisCall call = RedisCall.getInstance("zadd");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zadd(key, scoreMembers);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Double zaddIncr(String key, double score, String member, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zaddIncr");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Double returnValue = this.jedis.zaddIncr(key, score, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Double zaddIncr(byte[] key, double score, byte[] member, ZAddParams params) {
      RedisCall call = RedisCall.getInstance("zaddIncr");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Double returnValue = this.jedis.zaddIncr(key, score, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public long zcard(String key) {
      RedisCall call = RedisCall.getInstance("zcard");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zcard(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zcard(byte[] key) {
      RedisCall call = RedisCall.getInstance("zcard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zcard(key);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zcount(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zcount(byte[] key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zcount(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zcount(String key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public Set<byte[]> zdiff(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zdiff");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.zdiff(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<String> zdiff(String... keys) {
      RedisCall call = RedisCall.getInstance("zdiff");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.zdiff(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public long zdiffStore(byte[] dstkey, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zdiffStore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zdiffStore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zdiffStore(String dstkey, String... keys) {
      RedisCall call = RedisCall.getInstance("zdiffStore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.zdiffStore(dstkey, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public Set<Tuple> zdiffWithScores(String... keys) {
      RedisCall call = RedisCall.getInstance("zdiffWithScores");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zdiffWithScores(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Set<Tuple> zdiffWithScores(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zdiffWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zdiffWithScores(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Double zincrby(String key, double increment, String member, ZIncrByParams params) {
      RedisCall call = RedisCall.getInstance("zincrby");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Double returnValue = this.jedis.zincrby(key, increment, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Double zincrby(byte[] key, double increment, byte[] member, ZIncrByParams params) {
      RedisCall call = RedisCall.getInstance("zincrby");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Double returnValue = this.jedis.zincrby(key, increment, member, params);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public double zincrby(byte[] key, double increment, byte[] member) {
      RedisCall call = RedisCall.getInstance("zincrby");
      call.setClusterIp(this.ip);
      call.start();

      try {
         double returnValue = this.jedis.zincrby(key, increment, member);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public double zincrby(String key, double increment, String member) {
      RedisCall call = RedisCall.getInstance("zincrby");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         double returnValue = this.jedis.zincrby(key, increment, member);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Set<String> zinter(ZParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("zinter");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.zinter(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<byte[]> zinter(ZParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zinter");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.zinter(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<Tuple> zinterWithScores(ZParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zinterWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zinterWithScores(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<Tuple> zinterWithScores(ZParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("zinterWithScores");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zinterWithScores(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zintercard(long limit, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zintercard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zintercard(limit, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zintercard(byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zintercard");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zintercard(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zintercard(long limit, String... keys) {
      RedisCall call = RedisCall.getInstance("zintercard");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.zintercard(limit, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zintercard(String... keys) {
      RedisCall call = RedisCall.getInstance("zintercard");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         long returnValue = this.jedis.zintercard(keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zinterstore(byte[] dstkey, byte[]... sets) {
      RedisCall call = RedisCall.getInstance("zinterstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zinterstore(dstkey, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zinterstore(byte[] dstkey, ZParams params, byte[]... sets) {
      RedisCall call = RedisCall.getInstance("zinterstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zinterstore(dstkey, params, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zinterstore(String dstkey, ZParams params, String... sets) {
      RedisCall call = RedisCall.getInstance("zinterstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.zinterstore(dstkey, params, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zinterstore(String dstkey, String... sets) {
      RedisCall call = RedisCall.getInstance("zinterstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.zinterstore(dstkey, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zlexcount(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zlexcount");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zlexcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zlexcount(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zlexcount");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zlexcount(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public KeyValue<String, List<Tuple>> zmpop(SortedSetOption option, int count, String... keys) {
      RedisCall call = RedisCall.getInstance("zmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<Tuple>> returnValue = this.jedis.zmpop(option, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyValue<String, List<Tuple>> zmpop(SortedSetOption option, String... keys) {
      RedisCall call = RedisCall.getInstance("zmpop");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         KeyValue<String, List<Tuple>> returnValue = this.jedis.zmpop(option, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<byte[], List<Tuple>> zmpop(SortedSetOption option, int count, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<Tuple>> returnValue = this.jedis.zmpop(option, count, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public KeyValue<byte[], List<Tuple>> zmpop(SortedSetOption option, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zmpop");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<byte[], List<Tuple>> returnValue = this.jedis.zmpop(option, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Double> zmscore(String key, String... members) {
      RedisCall call = RedisCall.getInstance("zmscore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Double> returnValue = this.jedis.zmscore(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Double> zmscore(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("zmscore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Double> returnValue = this.jedis.zmscore(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Tuple> zpopmax(String key, int count) {
      RedisCall call = RedisCall.getInstance("zpopmax");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zpopmax(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Tuple zpopmax(String key) {
      RedisCall call = RedisCall.getInstance("zpopmax");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Tuple returnValue = this.jedis.zpopmax(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Tuple> zpopmax(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("zpopmax");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zpopmax(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Tuple zpopmax(byte[] key) {
      RedisCall call = RedisCall.getInstance("zpopmax");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Tuple returnValue = this.jedis.zpopmax(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<Tuple> zpopmin(String key, int count) {
      RedisCall call = RedisCall.getInstance("zpopmin");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zpopmin(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Tuple> zpopmin(byte[] key, int count) {
      RedisCall call = RedisCall.getInstance("zpopmin");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zpopmin(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Tuple zpopmin(byte[] key) {
      RedisCall call = RedisCall.getInstance("zpopmin");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Tuple returnValue = this.jedis.zpopmin(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public Tuple zpopmin(String key) {
      RedisCall call = RedisCall.getInstance("zpopmin");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Tuple returnValue = this.jedis.zpopmin(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public String zrandmember(String key) {
      RedisCall call = RedisCall.getInstance("zrandmember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         String returnValue = this.jedis.zrandmember(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<String> zrandmember(String key, long count) {
      RedisCall call = RedisCall.getInstance("zrandmember");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrandmember(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public byte[] zrandmember(byte[] key) {
      RedisCall call = RedisCall.getInstance("zrandmember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         byte[] returnValue = this.jedis.zrandmember(key);
         call.complete();
         return returnValue;
      } catch (JedisException var4) {
         call.complete(var4);
         throw var4;
      }
   }

   public List<byte[]> zrandmember(byte[] key, long count) {
      RedisCall call = RedisCall.getInstance("zrandmember");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrandmember(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrandmemberWithScores(String key, long count) {
      RedisCall call = RedisCall.getInstance("zrandmemberWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrandmemberWithScores(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrandmemberWithScores(byte[] key, long count) {
      RedisCall call = RedisCall.getInstance("zrandmemberWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrandmemberWithScores(key, count);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> zrange(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrange(byte[] key, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrange(key, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<String> zrange(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrange(String key, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrange(key, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<byte[]> zrangeByLex(byte[] key, byte[] min, byte[] max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByLex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByLex(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrangeByLex(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zrangeByLex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByLex(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> zrangeByLex(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zrangeByLex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByLex(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> zrangeByLex(String key, String min, String max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByLex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByLex(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrangeByScore(byte[] key, byte[] min, byte[] max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByScore(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrangeByScore(String key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrangeByScore(byte[] key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrangeByScore(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> zrangeByScore(byte[] key, double min, double max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrangeByScore(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<String> zrangeByScore(String key, String min, String max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByScore(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrangeByScore(String key, double min, double max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByScore(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<String> zrangeByScore(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(byte[] key, byte[] min, byte[] max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(byte[] key, double min, double max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(byte[] key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(String key, double min, double max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(String key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(String key, String min, String max, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeByScoreWithScores(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeByScoreWithScores(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrangeWithScores(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrangeWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeWithScores(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeWithScores(byte[] key, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrangeWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeWithScores(key, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public List<Tuple> zrangeWithScores(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrangeWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeWithScores(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrangeWithScores(String key, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrangeWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrangeWithScores(key, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zrangestore(byte[] dest, byte[] src, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrangestore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zrangestore(dest, src, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zrangestore(String dest, String src, ZRangeParams zRangeParams) {
      RedisCall call = RedisCall.getInstance("zrangestore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zrangestore(dest, src, zRangeParams);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public Long zrank(String key, String member) {
      RedisCall call = RedisCall.getInstance("zrank");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.zrank(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Long zrank(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("zrank");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.zrank(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<Long, Double> zrankWithScore(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("zrankWithScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<Long, Double> returnValue = this.jedis.zrankWithScore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<Long, Double> zrankWithScore(String key, String member) {
      RedisCall call = RedisCall.getInstance("zrankWithScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         KeyValue<Long, Double> returnValue = this.jedis.zrankWithScore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zrem(byte[] key, byte[]... members) {
      RedisCall call = RedisCall.getInstance("zrem");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zrem(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zrem(String key, String... members) {
      RedisCall call = RedisCall.getInstance("zrem");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zrem(key, members);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zremrangeByLex(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zremrangeByLex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByLex(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zremrangeByLex(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zremrangeByLex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByLex(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zremrangeByRank(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zremrangeByRank");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByRank(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zremrangeByRank(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zremrangeByRank");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByRank(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zremrangeByScore(byte[] key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zremrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zremrangeByScore(String key, double min, double max) {
      RedisCall call = RedisCall.getInstance("zremrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var9) {
         call.complete(var9);
         throw var9;
      }
   }

   public long zremrangeByScore(String key, String min, String max) {
      RedisCall call = RedisCall.getInstance("zremrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zremrangeByScore(byte[] key, byte[] min, byte[] max) {
      RedisCall call = RedisCall.getInstance("zremrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zremrangeByScore(key, min, max);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public List<String> zrevrange(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrevrange");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrevrange(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrevrange");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrange(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrevrangeByLex(byte[] key, byte[] max, byte[] min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByLex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByLex(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrevrangeByLex(byte[] key, byte[] max, byte[] min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByLex");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByLex(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> zrevrangeByLex(String key, String max, String min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByLex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByLex(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrevrangeByLex(String key, String max, String min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByLex");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByLex(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<byte[]> zrevrangeByScore(byte[] key, byte[] max, byte[] min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByScore(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> zrevrangeByScore(String key, double max, double min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByScore(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrevrangeByScore(String key, String max, String min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByScore(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<String> zrevrangeByScore(String key, double max, double min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByScore(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<byte[]> zrevrangeByScore(byte[] key, double max, double min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByScore(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<byte[]> zrevrangeByScore(byte[] key, double max, double min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByScore(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<byte[]> zrevrangeByScore(byte[] key, byte[] max, byte[] min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<byte[]> returnValue = this.jedis.zrevrangeByScore(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<String> zrevrangeByScore(String key, String max, String min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<String> returnValue = this.jedis.zrevrangeByScore(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(String key, String max, String min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(byte[] key, double max, double min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(byte[] key, double max, double min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(byte[] key, byte[] max, byte[] min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(byte[] key, byte[] max, byte[] min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(String key, double max, double min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var10) {
         call.complete(var10);
         throw var10;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(String key, double max, double min) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeByScoreWithScores(String key, String max, String min, int offset, int count) {
      RedisCall call = RedisCall.getInstance("zrevrangeByScoreWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeByScoreWithScores(key, max, min, offset, count);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeWithScores(byte[] key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrevrangeWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeWithScores(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public List<Tuple> zrevrangeWithScores(String key, long start, long stop) {
      RedisCall call = RedisCall.getInstance("zrevrangeWithScores");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         List<Tuple> returnValue = this.jedis.zrevrangeWithScores(key, start, stop);
         call.complete();
         return returnValue;
      } catch (JedisException var8) {
         call.complete(var8);
         throw var8;
      }
   }

   public Long zrevrank(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("zrevrank");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Long returnValue = this.jedis.zrevrank(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Long zrevrank(String key, String member) {
      RedisCall call = RedisCall.getInstance("zrevrank");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Long returnValue = this.jedis.zrevrank(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<Long, Double> zrevrankWithScore(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("zrevrankWithScore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         KeyValue<Long, Double> returnValue = this.jedis.zrevrankWithScore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public KeyValue<Long, Double> zrevrankWithScore(String key, String member) {
      RedisCall call = RedisCall.getInstance("zrevrankWithScore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         KeyValue<Long, Double> returnValue = this.jedis.zrevrankWithScore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<Tuple> zscan(byte[] key, byte[] cursor) {
      RedisCall call = RedisCall.getInstance("zscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<Tuple> returnValue = this.jedis.zscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public ScanResult<Tuple> zscan(String key, String cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("zscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<Tuple> returnValue = this.jedis.zscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<Tuple> zscan(byte[] key, byte[] cursor, ScanParams params) {
      RedisCall call = RedisCall.getInstance("zscan");
      call.setClusterIp(this.ip);
      call.start();

      try {
         ScanResult<Tuple> returnValue = this.jedis.zscan(key, cursor, params);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public ScanResult<Tuple> zscan(String key, String cursor) {
      RedisCall call = RedisCall.getInstance("zscan");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         ScanResult<Tuple> returnValue = this.jedis.zscan(key, cursor);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Double zscore(byte[] key, byte[] member) {
      RedisCall call = RedisCall.getInstance("zscore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Double returnValue = this.jedis.zscore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Double zscore(String key, String member) {
      RedisCall call = RedisCall.getInstance("zscore");
      call.setClusterIp(this.ip);
      call.setKey(key);
      call.start();

      try {
         Double returnValue = this.jedis.zscore(key, member);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<String> zunion(ZParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("zunion");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<String> returnValue = this.jedis.zunion(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<byte[]> zunion(ZParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zunion");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<byte[]> returnValue = this.jedis.zunion(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<Tuple> zunionWithScores(ZParams params, String... keys) {
      RedisCall call = RedisCall.getInstance("zunionWithScores");
      call.setClusterIp(this.ip);
      call.setKey(keys);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zunionWithScores(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public Set<Tuple> zunionWithScores(ZParams params, byte[]... keys) {
      RedisCall call = RedisCall.getInstance("zunionWithScores");
      call.setClusterIp(this.ip);
      call.start();

      try {
         Set<Tuple> returnValue = this.jedis.zunionWithScores(params, keys);
         call.complete();
         return returnValue;
      } catch (JedisException var5) {
         call.complete(var5);
         throw var5;
      }
   }

   public long zunionstore(byte[] dstkey, ZParams params, byte[]... sets) {
      RedisCall call = RedisCall.getInstance("zunionstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zunionstore(dstkey, params, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }

   public long zunionstore(String dstkey, String... sets) {
      RedisCall call = RedisCall.getInstance("zunionstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.zunionstore(dstkey, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zunionstore(byte[] dstkey, byte[]... sets) {
      RedisCall call = RedisCall.getInstance("zunionstore");
      call.setClusterIp(this.ip);
      call.start();

      try {
         long returnValue = this.jedis.zunionstore(dstkey, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var6) {
         call.complete(var6);
         throw var6;
      }
   }

   public long zunionstore(String dstkey, ZParams params, String... sets) {
      RedisCall call = RedisCall.getInstance("zunionstore");
      call.setClusterIp(this.ip);
      call.setKey(dstkey);
      call.start();

      try {
         long returnValue = this.jedis.zunionstore(dstkey, params, sets);
         call.complete();
         return returnValue;
      } catch (JedisException var7) {
         call.complete(var7);
         throw var7;
      }
   }
}
