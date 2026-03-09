package com.manageengine.ads.fw.authentication;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.List;

public class AuthObject {
   private Long userId;
   private Long loginId;
   private String domainName;
   private String userName;
   private HashMap aaaDetails;

   public Long getUserId() {
      return this.userId;
   }

   public Long getLoginId() {
      return this.loginId;
   }

   public String getUserName() {
      return this.userName;
   }

   public String getDomainName() {
      return this.domainName;
   }

   public HashMap getAaaDetails() {
      return this.aaaDetails;
   }

   public AuthObject(Long loginId) {
      this.init(loginId);
   }

   public boolean isDomainUser() {
      Credential credential = AuthUtil.getUserCredential();
      List roles = credential != null ? credential.getRoles() : null;
      return roles != null ? roles.contains("DomainUser") : false;
   }

   public boolean isOperator() {
      Credential credential = AuthUtil.getUserCredential();
      List roles = credential != null ? credential.getRoles() : null;
      return roles != null ? roles.contains("Operator") : false;
   }

   public boolean isAdmin() {
      Credential credential = AuthUtil.getUserCredential();
      List roles = credential != null ? credential.getRoles() : null;
      return roles != null ? roles.contains("Admin") : false;
   }

   private void init(Long loginId) {
      this.loginId = loginId;

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject dO = CommonUtil.getPersistence().get("AaaLogin", c);
         Row row = dO.getFirstRow("AaaLogin");
         this.userId = (Long)row.get("USER_ID");
         this.userName = (String)row.get("NAME");
         this.domainName = (String)row.get("DOMAINNAME");
         this.aaaDetails = ADSRoleHandler.getAAADetails(this.userId);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }
}
