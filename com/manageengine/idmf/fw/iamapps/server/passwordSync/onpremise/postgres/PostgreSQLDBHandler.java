package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.postgres;

import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONObject;
import org.postgresql.ds.PGSimpleDataSource;

public class PostgreSQLDBHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private String errorMessage;
   private String errorState;
   private PGSimpleDataSource pgsimpledatasource;
   private Connection pgconnection = null;
   String operation;
   private PostgreSQLDBAuthentication postgreauth = new PostgreSQLDBAuthentication();

   public PostgreSQLDBHandler() {
      this.host = null;
      this.status = new JSONObject();
   }

   private void openConnection(JSONObject host) throws Exception {
      this.pgconnection = this.postgreauth.openConnection(host);
   }

   private void closeConnection() throws Exception {
      try {
         this.pgconnection.close();
         logger.log(Level.INFO, "postgresql connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Problem while closing postgresql domain. {0} ", var2.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.postgres.internal_error");
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("HOST_NAME", details.getString("HOST_NAME"));
      this.host.put("USER_NAME", details.getString("USER_NAME"));
      this.host.put("PASSWORD", details.getString("PASSWORD"));
      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.getString(pName));
         }
      } else {
         this.host.put("DATABASE_NAME", details.getString("DATABASE_NAME"));
         this.host.put("PORT_NO", String.valueOf(details.get("PORT_NO")));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.postgreauth.authenticate(details);
   }

   public void passwordOps(JSONObject details) throws Exception {
      Statement stmt = null;

      try {
         this.openConnection(this.getHostInfo(details));
         String username = details.getString("END_USER_NAME");
         String newPassword = details.getString("NEW_PASSWORD");
         String resetQuery = "ALTER USER \"" + username.replace("\"", "\"\"") + "\" WITH ENCRYPTED PASSWORD '" + StrUtil.queryEscape(newPassword) + "'";
         stmt = this.pgconnection.createStatement();
         if (stmt.executeUpdate(resetQuery) == 0) {
            logger.log(
               Level.INFO,
               "Password {0} in postgresql DB for the user: {1} has been done",
               new Object[]{this.operation, StringEscapeUtils.escapeJava(username)}
            );
            this.status.put("sSTATUS", "idm.nonad.pwdsync.postgres.password_" + this.operation + "_success");
         } else {
            logger.log(
               Level.INFO, "Password {0} in postgresql DB for the user: {1} Failed!", new Object[]{this.operation, StringEscapeUtils.escapeJava(username)}
            );
            this.status.put("eSTATUS", "idm.nonad.pwdsync.postgres." + this.operation + "_internal_error");
         }
      } catch (SQLException var16) {
         this.errorMessage = var16.getMessage();
         this.errorState = var16.getSQLState();
         PostgreSQLDBException.setErrorStatus(this.status, this.errorState, this.errorMessage);
         logger.log(
            Level.INFO,
            "Exception occured in {0} password - ErrorState:{1} Detailed Message: {2}",
            new Object[]{this.operation, this.errorState, this.errorMessage}
         );
      } catch (Exception var17) {
         this.errorMessage = var17.getMessage();
         if (this.errorMessage == null) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.postgres.server_outdated");
            logger.log(Level.INFO, "Max connection error thrown while trying to connect with admin configuration");
         }

         if (this.errorMessage.contains("idm.nonad.pwdsync.postgres.error.host_port")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.postgres.server_down");
         } else {
            logger.log(
               Level.INFO,
               "Password {0} in postgresql DB for the user: {1} Failed! due to outdated configuration.",
               new Object[]{this.operation, details.getString("END_USER_NAME")}
            );
            this.status.put("eSTATUS", "idm.nonad.pwdsync.postgres.server_outdated");
         }

         logger.log(Level.INFO, "Exception occured in {0} password  - Detailed Message: {1}", new Object[]{this.operation, this.errorMessage});
      } finally {
         try {
            if (stmt != null) {
               stmt.close();
            }

            if (this.pgconnection != null) {
               this.closeConnection();
            }
         } catch (Exception var15) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var15);
         }
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.operation = "reset";
      this.passwordOps(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.operation = "change";
      this.passwordOps(details);
   }

   @Override
   public boolean connectAccount(JSONObject param1) throws Exception {
      // $VF: Couldn't be decompiled
      // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
      // java.lang.RuntimeException: parsing failure!
      //   at org.jetbrains.java.decompiler.modules.decompiler.decompose.DomHelper.parseGraph(DomHelper.java:211)
      //   at org.jetbrains.java.decompiler.main.rels.MethodProcessor.codeToJava(MethodProcessor.java:184)
      //
      // Bytecode:
      // 000: aconst_null
      // 001: astore 2
      // 002: aconst_null
      // 003: astore 3
      // 004: aconst_null
      // 005: astore 4
      // 007: aload 1
      // 008: ldc "USER_NAME"
      // 00a: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 00d: astore 5
      // 00f: aload 1
      // 010: ldc "PASSWORD"
      // 012: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 015: astore 6
      // 017: aload 1
      // 018: ldc "ADMIN_USER_NAME"
      // 01a: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 01d: astore 7
      // 01f: aload 1
      // 020: ldc "ADMIN_PASSWORD"
      // 022: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 025: astore 8
      // 027: aload 1
      // 028: ldc "USER_NAME"
      // 02a: aload 7
      // 02c: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 02f: pop
      // 030: aload 1
      // 031: ldc "PASSWORD"
      // 033: aload 8
      // 035: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 038: pop
      // 039: aload 1
      // 03a: ldc "END_USER_NAME"
      // 03c: aload 5
      // 03e: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 041: pop
      // 042: aload 0
      // 043: aload 0
      // 044: aload 1
      // 045: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.getHostInfo (Lorg/json/JSONObject;)Lorg/json/JSONObject;
      // 048: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.openConnection (Lorg/json/JSONObject;)V
      // 04b: ldc "select * from pg_roles where rolname=?"
      // 04d: astore 9
      // 04f: aload 0
      // 050: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 053: aload 9
      // 055: invokeinterface java/sql/Connection.prepareStatement (Ljava/lang/String;)Ljava/sql/PreparedStatement; 2
      // 05a: astore 2
      // 05b: aload 2
      // 05c: bipush 1
      // 05d: aload 5
      // 05f: invokestatic com/manageengine/ads/fw/util/StrUtil.queryEscape (Ljava/lang/String;)Ljava/lang/String;
      // 062: invokeinterface java/sql/PreparedStatement.setString (ILjava/lang/String;)V 3
      // 067: aload 2
      // 068: invokeinterface java/sql/PreparedStatement.executeQuery ()Ljava/sql/ResultSet; 1
      // 06d: astore 4
      // 06f: aload 4
      // 071: invokeinterface java/sql/ResultSet.next ()Z 1
      // 076: ifeq 2da
      // 079: aload 0
      // 07a: new org/postgresql/ds/PGSimpleDataSource
      // 07d: dup
      // 07e: invokespecial org/postgresql/ds/PGSimpleDataSource.<init> ()V
      // 081: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 084: aload 0
      // 085: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 088: aload 0
      // 089: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.host Lorg/json/JSONObject;
      // 08c: ldc "PORT_NO"
      // 08e: invokevirtual org/json/JSONObject.getInt (Ljava/lang/String;)I
      // 091: invokevirtual org/postgresql/ds/PGSimpleDataSource.setPortNumber (I)V
      // 094: aload 0
      // 095: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 098: aload 0
      // 099: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.host Lorg/json/JSONObject;
      // 09c: ldc "HOST_NAME"
      // 09e: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 0a1: invokevirtual org/postgresql/ds/PGSimpleDataSource.setServerName (Ljava/lang/String;)V
      // 0a4: aload 0
      // 0a5: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 0a8: aload 0
      // 0a9: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.host Lorg/json/JSONObject;
      // 0ac: ldc "DATABASE_NAME"
      // 0ae: invokevirtual org/json/JSONObject.getString (Ljava/lang/String;)Ljava/lang/String;
      // 0b1: invokevirtual org/postgresql/ds/PGSimpleDataSource.setDatabaseName (Ljava/lang/String;)V
      // 0b4: aload 0
      // 0b5: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 0b8: aload 5
      // 0ba: invokevirtual org/postgresql/ds/PGSimpleDataSource.setUser (Ljava/lang/String;)V
      // 0bd: aload 0
      // 0be: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 0c1: aload 6
      // 0c3: invokevirtual org/postgresql/ds/PGSimpleDataSource.setPassword (Ljava/lang/String;)V
      // 0c6: aload 0
      // 0c7: aload 0
      // 0c8: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgsimpledatasource Lorg/postgresql/ds/PGSimpleDataSource;
      // 0cb: invokevirtual org/postgresql/ds/PGSimpleDataSource.getConnection ()Ljava/sql/Connection;
      // 0ce: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 0d1: aload 1
      // 0d2: ldc "USER_NAME"
      // 0d4: aload 5
      // 0d6: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 0d9: pop
      // 0da: aload 1
      // 0db: ldc "PASSWORD"
      // 0dd: aload 6
      // 0df: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 0e2: pop
      // 0e3: aload 0
      // 0e4: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 0e7: ifnull 0ee
      // 0ea: aload 0
      // 0eb: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.closeConnection ()V
      // 0ee: goto 2d7
      // 0f1: astore 10
      // 0f3: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 0f6: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 0f9: ldc "Error In closing Connections"
      // 0fb: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 0fe: goto 2d7
      // 101: astore 10
      // 103: aload 0
      // 104: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 107: ldc "eSTATUS"
      // 109: ldc "idm.nonad.pwdsync.postgres.port_out_range"
      // 10b: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 10e: pop
      // 10f: aload 0
      // 110: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 113: ifnull 11a
      // 116: aload 0
      // 117: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.closeConnection ()V
      // 11a: goto 2d7
      // 11d: astore 10
      // 11f: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 122: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 125: ldc "Error In closing Connections"
      // 127: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 12a: goto 2d7
      // 12d: astore 10
      // 12f: aload 0
      // 130: aload 10
      // 132: invokevirtual java/sql/SQLException.getMessage ()Ljava/lang/String;
      // 135: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 138: aload 0
      // 139: aload 10
      // 13b: invokevirtual java/sql/SQLException.getSQLState ()Ljava/lang/String;
      // 13e: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 141: aload 0
      // 142: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 145: ldc "28P01"
      // 147: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 14a: ifeq 15c
      // 14d: aload 0
      // 14e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 151: ldc "eSTATUS"
      // 153: ldc "idm.nonad.pwdsync.postgres.invalid_password"
      // 155: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 158: pop
      // 159: goto 240
      // 15c: aload 0
      // 15d: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 160: ldc "08004"
      // 162: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 165: ifne 174
      // 168: aload 0
      // 169: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 16c: ldc "08001"
      // 16e: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 171: ifeq 183
      // 174: aload 0
      // 175: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 178: ldc "eSTATUS"
      // 17a: ldc "idm.nonad.pwdsync.postgres.server_down"
      // 17c: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 17f: pop
      // 180: goto 240
      // 183: aload 0
      // 184: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 187: ldc "28000"
      // 189: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 18c: ifeq 1e3
      // 18f: aload 10
      // 191: invokevirtual java/sql/SQLException.getMessage ()Ljava/lang/String;
      // 194: ldc "FATAL: role"
      // 196: invokevirtual java/lang/String.contains (Ljava/lang/CharSequence;)Z
      // 199: ifeq 1b8
      // 19c: aload 10
      // 19e: invokevirtual java/sql/SQLException.getMessage ()Ljava/lang/String;
      // 1a1: ldc "is not permitted to log in"
      // 1a3: invokevirtual java/lang/String.contains (Ljava/lang/CharSequence;)Z
      // 1a6: ifeq 1b8
      // 1a9: aload 0
      // 1aa: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 1ad: ldc "eSTATUS"
      // 1af: ldc "idm.nonad.pwdsync.postgres.account_disabled"
      // 1b1: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 1b4: pop
      // 1b5: goto 240
      // 1b8: aload 10
      // 1ba: invokevirtual java/sql/SQLException.getMessage ()Ljava/lang/String;
      // 1bd: ldc "FATAL: no pg_hba.conf entry"
      // 1bf: invokevirtual java/lang/String.contains (Ljava/lang/CharSequence;)Z
      // 1c2: ifeq 1d4
      // 1c5: aload 0
      // 1c6: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 1c9: ldc "eSTATUS"
      // 1cb: ldc "idm.nonad.pwdsync.postgres.host_file_entry"
      // 1cd: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 1d0: pop
      // 1d1: goto 240
      // 1d4: aload 0
      // 1d5: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 1d8: ldc "eSTATUS"
      // 1da: ldc "idm.nonad.pwdsync.postgres.internal_error"
      // 1dc: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 1df: pop
      // 1e0: goto 240
      // 1e3: aload 0
      // 1e4: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 1e7: ldc "3D000"
      // 1e9: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 1ec: ifeq 1fe
      // 1ef: aload 0
      // 1f0: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 1f3: ldc "eSTATUS"
      // 1f5: ldc "idm.nonad.pwdsync.postgres.server_outdated"
      // 1f7: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 1fa: pop
      // 1fb: goto 240
      // 1fe: aload 0
      // 1ff: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 202: ldc "53300"
      // 204: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 207: ifeq 219
      // 20a: aload 0
      // 20b: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 20e: ldc "eSTATUS"
      // 210: ldc "ads.common.error.max_error_connection"
      // 212: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 215: pop
      // 216: goto 240
      // 219: aload 0
      // 21a: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 21d: ldc "XX000"
      // 21f: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 222: ifeq 234
      // 225: aload 0
      // 226: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 229: ldc "eSTATUS"
      // 22b: ldc "idm.nonad.pwdsync.postgres.host_file_entry"
      // 22d: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 230: pop
      // 231: goto 240
      // 234: aload 0
      // 235: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 238: ldc "eSTATUS"
      // 23a: ldc "idm.nonad.pwdsync.postgres.internal_error"
      // 23c: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 23f: pop
      // 240: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 243: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 246: ldc "Problem while Executing connection in PostgreSQL Database: Error state:{0} Detailed Message : {1}"
      // 248: bipush 2
      // 249: anewarray 236
      // 24c: dup
      // 24d: bipush 0
      // 24e: aload 0
      // 24f: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 252: aastore
      // 253: dup
      // 254: bipush 1
      // 255: aload 0
      // 256: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 259: aastore
      // 25a: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;[Ljava/lang/Object;)V
      // 25d: aload 0
      // 25e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 261: ifnull 268
      // 264: aload 0
      // 265: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.closeConnection ()V
      // 268: goto 2d7
      // 26b: astore 10
      // 26d: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 270: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 273: ldc "Error In closing Connections"
      // 275: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 278: goto 2d7
      // 27b: astore 10
      // 27d: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 280: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 283: ldc "Problem while connecting postgresql domain. {0} "
      // 285: aload 10
      // 287: invokevirtual java/lang/Exception.getMessage ()Ljava/lang/String;
      // 28a: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Object;)V
      // 28d: aload 0
      // 28e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 291: ldc "eSTATUS"
      // 293: ldc "idm.nonad.pwdsync.postgres.internal_error"
      // 295: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 298: pop
      // 299: aload 0
      // 29a: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 29d: ifnull 2a4
      // 2a0: aload 0
      // 2a1: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.closeConnection ()V
      // 2a4: goto 2d7
      // 2a7: astore 10
      // 2a9: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 2ac: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 2af: ldc "Error In closing Connections"
      // 2b1: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 2b4: goto 2d7
      // 2b7: astore 11
      // 2b9: aload 0
      // 2ba: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 2bd: ifnull 2c4
      // 2c0: aload 0
      // 2c1: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.closeConnection ()V
      // 2c4: goto 2d4
      // 2c7: astore 12
      // 2c9: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 2cc: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 2cf: ldc "Error In closing Connections"
      // 2d1: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 2d4: aload 11
      // 2d6: athrow
      // 2d7: goto 2f1
      // 2da: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 2dd: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 2e0: ldc " User not found in PostgreSQL Database"
      // 2e2: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 2e5: aload 0
      // 2e6: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 2e9: ldc "eSTATUS"
      // 2eb: ldc "idm.nonad.pwdsync.postgres.user_not_found"
      // 2ed: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 2f0: pop
      // 2f1: aload 3
      // 2f2: ifnull 2fb
      // 2f5: aload 3
      // 2f6: invokeinterface java/sql/Statement.close ()V 1
      // 2fb: aload 2
      // 2fc: ifnull 305
      // 2ff: aload 2
      // 300: invokeinterface java/sql/PreparedStatement.close ()V 1
      // 305: aload 0
      // 306: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 309: ldc "eSTATUS"
      // 30b: invokevirtual org/json/JSONObject.has (Ljava/lang/String;)Z
      // 30e: ifeq 325
      // 311: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 314: dup
      // 315: aload 0
      // 316: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 319: aload 0
      // 31a: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 31d: aload 0
      // 31e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 321: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 324: athrow
      // 325: aload 4
      // 327: ifnull 331
      // 32a: aload 4
      // 32c: invokeinterface java/sql/ResultSet.close ()V 1
      // 331: aload 0
      // 332: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 335: ifnull 341
      // 338: aload 0
      // 339: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 33c: invokeinterface java/sql/Connection.close ()V 1
      // 341: goto 585
      // 344: astore 5
      // 346: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 349: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 34c: ldc "Exception :: "
      // 34e: aload 5
      // 350: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
      // 353: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 356: dup
      // 357: aload 0
      // 358: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 35b: aload 0
      // 35c: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 35f: aload 0
      // 360: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 363: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 366: athrow
      // 367: astore 5
      // 369: aload 0
      // 36a: aload 5
      // 36c: invokevirtual java/sql/SQLException.getMessage ()Ljava/lang/String;
      // 36f: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 372: aload 0
      // 373: aload 5
      // 375: invokevirtual java/sql/SQLException.getSQLState ()Ljava/lang/String;
      // 378: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 37b: aload 0
      // 37c: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 37f: ldc "42501"
      // 381: invokevirtual java/lang/String.equals (Ljava/lang/Object;)Z
      // 384: ifeq 396
      // 387: aload 0
      // 388: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 38b: ldc "eSTATUS"
      // 38d: ldc "idm.nonad.pwdsync.postgres.underprivileged_admin"
      // 38f: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 392: pop
      // 393: goto 3a2
      // 396: aload 0
      // 397: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 39a: ldc "eSTATUS"
      // 39c: ldc "idm.nonad.pwdsync.postgres.internal_error"
      // 39e: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 3a1: pop
      // 3a2: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 3a5: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 3a8: ldc "Problem while Executing connection in PostgreSQL Database: Error State:{0} Detailed Message : {1}"
      // 3aa: bipush 2
      // 3ab: anewarray 236
      // 3ae: dup
      // 3af: bipush 0
      // 3b0: aload 0
      // 3b1: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 3b4: aastore
      // 3b5: dup
      // 3b6: bipush 1
      // 3b7: aload 0
      // 3b8: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 3bb: aastore
      // 3bc: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;[Ljava/lang/Object;)V
      // 3bf: aload 3
      // 3c0: ifnull 3c9
      // 3c3: aload 3
      // 3c4: invokeinterface java/sql/Statement.close ()V 1
      // 3c9: aload 2
      // 3ca: ifnull 3d3
      // 3cd: aload 2
      // 3ce: invokeinterface java/sql/PreparedStatement.close ()V 1
      // 3d3: aload 0
      // 3d4: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 3d7: ldc "eSTATUS"
      // 3d9: invokevirtual org/json/JSONObject.has (Ljava/lang/String;)Z
      // 3dc: ifeq 3f3
      // 3df: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 3e2: dup
      // 3e3: aload 0
      // 3e4: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 3e7: aload 0
      // 3e8: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 3eb: aload 0
      // 3ec: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 3ef: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 3f2: athrow
      // 3f3: aload 4
      // 3f5: ifnull 3ff
      // 3f8: aload 4
      // 3fa: invokeinterface java/sql/ResultSet.close ()V 1
      // 3ff: aload 0
      // 400: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 403: ifnull 40f
      // 406: aload 0
      // 407: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 40a: invokeinterface java/sql/Connection.close ()V 1
      // 40f: goto 585
      // 412: astore 5
      // 414: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 417: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 41a: ldc "Exception :: "
      // 41c: aload 5
      // 41e: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
      // 421: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 424: dup
      // 425: aload 0
      // 426: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 429: aload 0
      // 42a: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 42d: aload 0
      // 42e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 431: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 434: athrow
      // 435: astore 5
      // 437: aload 0
      // 438: aload 5
      // 43a: invokevirtual java/lang/Exception.getMessage ()Ljava/lang/String;
      // 43d: putfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 440: aload 0
      // 441: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 444: ifnonnull 45e
      // 447: aload 0
      // 448: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 44b: ldc "eSTATUS"
      // 44d: ldc "idm.nonad.pwdsync.postgres.server_outdated"
      // 44f: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 452: pop
      // 453: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 456: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 459: ldc "max connection error thrown while trying to connect with admin configuration"
      // 45b: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;)V
      // 45e: aload 0
      // 45f: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 462: ldc "idm.nonad.pwdsync.postgres.error.host_port"
      // 464: invokevirtual java/lang/String.contains (Ljava/lang/CharSequence;)Z
      // 467: ifeq 479
      // 46a: aload 0
      // 46b: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 46e: ldc "eSTATUS"
      // 470: ldc "idm.nonad.pwdsync.postgres.server_down"
      // 472: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 475: pop
      // 476: goto 485
      // 479: aload 0
      // 47a: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 47d: ldc "eSTATUS"
      // 47f: ldc "idm.nonad.pwdsync.postgres.server_outdated"
      // 481: invokevirtual org/json/JSONObject.put (Ljava/lang/String;Ljava/lang/Object;)Lorg/json/JSONObject;
      // 484: pop
      // 485: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 488: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 48b: ldc "Problem while Executing connection in PostgreSQL Database: Detailed Message : {0}"
      // 48d: aload 0
      // 48e: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 491: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Object;)V
      // 494: aload 3
      // 495: ifnull 49e
      // 498: aload 3
      // 499: invokeinterface java/sql/Statement.close ()V 1
      // 49e: aload 2
      // 49f: ifnull 4a8
      // 4a2: aload 2
      // 4a3: invokeinterface java/sql/PreparedStatement.close ()V 1
      // 4a8: aload 0
      // 4a9: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 4ac: ldc "eSTATUS"
      // 4ae: invokevirtual org/json/JSONObject.has (Ljava/lang/String;)Z
      // 4b1: ifeq 4c8
      // 4b4: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 4b7: dup
      // 4b8: aload 0
      // 4b9: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 4bc: aload 0
      // 4bd: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 4c0: aload 0
      // 4c1: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 4c4: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 4c7: athrow
      // 4c8: aload 4
      // 4ca: ifnull 4d4
      // 4cd: aload 4
      // 4cf: invokeinterface java/sql/ResultSet.close ()V 1
      // 4d4: aload 0
      // 4d5: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 4d8: ifnull 4e4
      // 4db: aload 0
      // 4dc: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 4df: invokeinterface java/sql/Connection.close ()V 1
      // 4e4: goto 585
      // 4e7: astore 5
      // 4e9: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 4ec: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 4ef: ldc "Exception :: "
      // 4f1: aload 5
      // 4f3: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
      // 4f6: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 4f9: dup
      // 4fa: aload 0
      // 4fb: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 4fe: aload 0
      // 4ff: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 502: aload 0
      // 503: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 506: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 509: athrow
      // 50a: astore 13
      // 50c: aload 3
      // 50d: ifnull 516
      // 510: aload 3
      // 511: invokeinterface java/sql/Statement.close ()V 1
      // 516: aload 2
      // 517: ifnull 520
      // 51a: aload 2
      // 51b: invokeinterface java/sql/PreparedStatement.close ()V 1
      // 520: aload 0
      // 521: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 524: ldc "eSTATUS"
      // 526: invokevirtual org/json/JSONObject.has (Ljava/lang/String;)Z
      // 529: ifeq 540
      // 52c: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 52f: dup
      // 530: aload 0
      // 531: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 534: aload 0
      // 535: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 538: aload 0
      // 539: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 53c: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 53f: athrow
      // 540: aload 4
      // 542: ifnull 54c
      // 545: aload 4
      // 547: invokeinterface java/sql/ResultSet.close ()V 1
      // 54c: aload 0
      // 54d: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 550: ifnull 55c
      // 553: aload 0
      // 554: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.pgconnection Ljava/sql/Connection;
      // 557: invokeinterface java/sql/Connection.close ()V 1
      // 55c: goto 582
      // 55f: astore 14
      // 561: getstatic com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.logger Ljava/util/logging/Logger;
      // 564: getstatic java/util/logging/Level.INFO Ljava/util/logging/Level;
      // 567: ldc "Exception :: "
      // 569: aload 14
      // 56b: invokevirtual java/util/logging/Logger.log (Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
      // 56e: new com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException
      // 571: dup
      // 572: aload 0
      // 573: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.status Lorg/json/JSONObject;
      // 576: aload 0
      // 577: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorState Ljava/lang/String;
      // 57a: aload 0
      // 57b: getfield com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBHandler.errorMessage Ljava/lang/String;
      // 57e: invokespecial com/manageengine/idmf/fw/iamapps/server/passwordSync/onpremise/postgres/PostgreSQLDBException.<init> (Lorg/json/JSONObject;Ljava/lang/String;Ljava/lang/String;)V
      // 581: athrow
      // 582: aload 13
      // 584: athrow
      // 585: bipush 1
      // 586: ireturn
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS"));
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS"));
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
