package com.manageengine.ads.fw.common.credentials.scopevalidator;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialConstants;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class BasePermissionValidator {
   private static final Logger LOGGER = Logger.getLogger(BasePermissionValidator.class.getName());
   protected JSONArray permissionType = new JSONArray();
   protected List<CredentialConstants.PERMISSION_RULE> permissionRule = new ArrayList<>();

   protected void parsePermissionRule(DataObject permissionDO) {
      try {
         String permissionString = (String)permissionDO.getRow("ADSCredentialValidatorRule").get("PERMISSION_RULE");
         if (permissionString.startsWith("{")) {
            permissionString = permissionString.replace("{", "").replace("}", "");
         }

         String[] permissionArray = permissionString.split("&");

         for (String permission : permissionArray) {
            String[] rule = permission.split("\\.");
            this.permissionType.put(rule[0]);
            if (rule[1].startsWith("[")) {
               rule[1] = rule[1].replace("[", "").replace("]", "");
               this.permissionRule.add(CredentialConstants.PERMISSION_RULE.getPermissionRule(Integer.valueOf(rule[1])));
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error Occurred while parsing permission rule :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   protected JSONArray getPermissionList(String type, DataObject permissionDO) {
      try {
         JSONArray permissionArray = new JSONArray();
         Criteria permissionTypeCriteria = new Criteria(Column.getColumn("ADSCredentialPermissionList", "PERMISSION_TYPE"), type, 0);
         Iterator<Row> permissionRowIterator = permissionDO.getRows("ADSCredentialPermissionList", permissionTypeCriteria);

         while (permissionRowIterator.hasNext()) {
            Row permissionRow = permissionRowIterator.next();
            permissionArray.put(permissionRow.get("PERMISSION_NAME"));
         }

         return permissionArray;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred while parsing permission rule :: " + var7.getMessage(), (Throwable)var7);
         return null;
      }
   }

   public Boolean validateCredentialPermissions(BaseCredential credential, DataObject permissionDO) {
      return true;
   }
}
