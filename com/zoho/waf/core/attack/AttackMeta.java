package com.zoho.waf.core.attack;

public enum AttackMeta {
   OTHERS("ZWA_ID_0000", null),
   VULNERABILITY_SCAN("ZWA_ID_0001", null),
   MALWARE_INFECTION("ZWA_ID_0002", null),
   IDENTITY_SPOOFING("ZWA_ID_0003", null),
   PATH_TRAVERSAL("ZWA_ID_0004", null),
   WEB_PARAMETER_TAMPERING("ZWA_ID_0005", null),
   AUTHENTICATION_ABUSE("ZWA_ID_0006", null),
   BRUTE_FORCE_ATTACK("ZWA_ID_0007", null),
   PRIVILEGE_ABUSE("ZWA_ID_0008", null),
   CROSS_SITE_REQUEST_FORGERY("ZWA_ID_0009", null),
   CLIENT_SERVER_PROTOCOL_MANIPULATION("ZWA_ID_0010", null),
   FILE_MANIPULATION("ZWA_ID_0011", null),
   CROSS_SITE_SCRIPTING("ZWA_ID_0012", null),
   ZIP_SLIP("ZWA_ID_0013", null),
   SPAM("ZWA_ID_0014", null),
   DOS("ZWA_ID_0015", null),
   CROSS_SITE_TRACING("ZWA_ID_0016", null),
   REMOTE_CODE_INCLUSION("ZWA_ID_0017", null),
   SERVER_SIDE_REQUEST_FORGERY("ZWA_ID_0018", null),
   COMMAND_INJECTION("ZWA_ID_0019", null),
   SERIALIZED_DATA_EXTERNAL_LINKING("ZWA_ID_0020", null),
   SQL_INJECTION("ZWA_ID_0021", null),
   OS_COMMAND_INJECTION("ZWA_ID_0022", null),
   CODE_INJECTION("ZWA_ID_0023", null);

   private String id;
   private String desc;

   private AttackMeta(String id, String desc) {
      this.id = id;
      this.desc = desc;
   }

   public String getId() {
      return this.id;
   }

   public String getDesc() {
      return this.desc;
   }

   public static AttackMeta getAttackMetaByName(String name) {
      for (AttackMeta attackMeta : values()) {
         if (attackMeta.name().equals(name)) {
            return attackMeta;
         }
      }

      return null;
   }

   // $VF: synthetic method
   private static AttackMeta[] $values() {
      return new AttackMeta[]{
         OTHERS,
         VULNERABILITY_SCAN,
         MALWARE_INFECTION,
         IDENTITY_SPOOFING,
         PATH_TRAVERSAL,
         WEB_PARAMETER_TAMPERING,
         AUTHENTICATION_ABUSE,
         BRUTE_FORCE_ATTACK,
         PRIVILEGE_ABUSE,
         CROSS_SITE_REQUEST_FORGERY,
         CLIENT_SERVER_PROTOCOL_MANIPULATION,
         FILE_MANIPULATION,
         CROSS_SITE_SCRIPTING,
         ZIP_SLIP,
         SPAM,
         DOS,
         CROSS_SITE_TRACING,
         REMOTE_CODE_INCLUSION,
         SERVER_SIDE_REQUEST_FORGERY,
         COMMAND_INJECTION,
         SERIALIZED_DATA_EXTERNAL_LINKING,
         SQL_INJECTION,
         OS_COMMAND_INJECTION,
         CODE_INJECTION
      };
   }
}
