package com.zoho.waf.agent.resource;

import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class AppHttpAPIResource extends AppAPIResource {
   private String path;
   private String method;

   public AppHttpAPIResource(String serverName, int serverPort, String path, String method) {
      super(getName(serverName, serverPort, path, method), serverName, serverPort, APIDefinition.PROTOCOL.HTTP);
      this.path = path;
      this.method = method;
   }

   public AppHttpAPIResource(DataFormat data) {
      super(data);
      this.path = data.getString("PATH");
      this.method = data.getString("METHOD");
   }

   public String getPath() {
      return this.path;
   }

   public String getMethod() {
      return this.method;
   }

   @Override
   public int hashCode() {
      int result = super.hashCode();
      return HashCodeUtil.hash(result, HashCodeUtil.hashCode(this.path), HashCodeUtil.hashCode(this.method));
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!super.equals(obj)) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         AppHttpAPIResource other = (AppHttpAPIResource)obj;
         if (this.method == null) {
            if (other.method != null) {
               return false;
            }
         } else if (!this.method.equals(other.method)) {
            return false;
         }

         if (this.path == null) {
            if (other.path != null) {
               return false;
            }
         } else if (!this.path.equals(other.path)) {
            return false;
         }

         return true;
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("PATH", this.getPath());
      ro.put("METHOD", this.getMethod());
      return ro;
   }

   private static String getName(String serverName, int serverPort, String path, String method) {
      return method + ":" + StringUtil.toLowerCase(APIDefinition.PROTOCOL.HTTP.name()) + ":" + serverName + ":" + serverPort + ":" + path;
   }
}
