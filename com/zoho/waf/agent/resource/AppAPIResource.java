package com.zoho.waf.agent.resource;

import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class AppAPIResource extends AppResource {
   private APIDefinition.PROTOCOL protocol;
   private String serverName;
   private int serverPort;

   public AppAPIResource(String name, String serverName, int serverPort, APIDefinition.PROTOCOL protocol) {
      super(name, AppResource.RESOURCE_TYPE.API);
      this.protocol = protocol;
      this.serverName = serverName;
      this.serverPort = serverPort;
   }

   public AppAPIResource(DataFormat data) {
      super(data);
      this.protocol = APIDefinition.PROTOCOL.valueOf(data.getString("PROTOCOL"));
      this.serverName = data.getString("SERVER_NAME");
      Object serverPortObj = data.get("SERVER_PORT");
      if (serverPortObj != null) {
         this.serverPort = serverPortObj instanceof Integer ? (Integer)serverPortObj : Integer.parseInt((String)serverPortObj);
      }
   }

   public APIDefinition.PROTOCOL getProtocol() {
      return this.protocol;
   }

   public String getProtocolAsString() {
      return this.protocol.name();
   }

   public String getServerName() {
      return this.serverName;
   }

   public int getServerPort() {
      return this.serverPort;
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash((long)HashCodeUtil.hashCode(this.serverName), (long)HashCodeUtil.hashCode(this.protocol));
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         AppAPIResource other = (AppAPIResource)obj;
         if (this.serverName == null) {
            if (other.serverName != null) {
               return false;
            }
         } else if (!this.serverName.equals(other.serverName)) {
            return false;
         }

         return this.protocol == other.protocol;
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("PROTOCOL", this.getProtocol().name());
      data.put("SERVER_NAME", this.getServerName());
      data.put("SERVER_PORT", this.getServerPort());
      return data;
   }

   public static <R extends AppResource> R getInstance(DataFormat data) {
      APIDefinition.PROTOCOL protocol = APIDefinition.PROTOCOL.valueOf(data.getString("PROTOCOL"));
      switch (protocol) {
         case HTTP:
            return (R)(new AppHttpAPIResource(data));
         default:
            return null;
      }
   }
}
