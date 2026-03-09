package com.manageengine.ads.fw.onpremise.delegation;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import java.text.MessageFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultCentralisedTechnicianImpl implements CentralisedTechnicianInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public Long getDefaultRoleId() {
      Long operatorRoleId = null;

      try {
         operatorRoleId = AuthUtil.getRoleId("Operator");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getting default role id");
      }

      return operatorRoleId;
   }

   @Override
   public boolean canSyncTechnician(String userName, String domainName, JSONObject delegationDetails, JSONArray roleDetails, Long productId) {
      return true;
   }

   @Override
   public int getTechnicianAddLimit() {
      return 10;
   }

   @Override
   public boolean isValidTechnicianPassword(String userName, String password) {
      return true;
   }

   @Override
   public JSONObject getPasswordPolicy(ADSResourceBundle rb) {
      JSONObject passwordPolicy = new JSONObject();
      JSONArray policyCriteriaFields = new JSONArray();
      policyCriteriaFields.put(
         new JSONObject().put("CRITERIA_NAME", "exclude_username").put("CRITERIA_CONTENT", rb.getString("ads.tech_mgmt.pass_check.same_username_pass"))
      );
      policyCriteriaFields.put(
         new JSONObject()
            .put("CRITERIA_NAME", "min_max_length")
            .put("CRITERIA_CONTENT", MessageFormat.format(rb.getString("ads.tech_mgmt.pass_check.minmax_length"), 8, 20))
      );
      policyCriteriaFields.put(
         new JSONObject()
            .put("CRITERIA_NAME", "spl_char_count")
            .put("CRITERIA_CONTENT", MessageFormat.format(rb.getString("ads.tech_mgmt.pass_check.min_spl_char"), 1))
      );
      policyCriteriaFields.put(
         new JSONObject().put("CRITERIA_NAME", "lowercase_uppercase_count").put("CRITERIA_CONTENT", rb.getString("ads.tech_mgmt.pass_check.both_cases"))
      );
      policyCriteriaFields.put(
         new JSONObject()
            .put("CRITERIA_NAME", "numerical_count")
            .put("CRITERIA_CONTENT", MessageFormat.format(rb.getString("ads.tech_mgmt.pass_check.min_num"), 1))
      );
      passwordPolicy.put("POLICY_DISPLAY_FIELDS", policyCriteriaFields);
      JSONObject policyCriteria = new JSONObject();
      policyCriteria.put("EXCLUDE_USERNAME", 1);
      policyCriteria.put("MIN_MAX_LENGTH", "8_20");
      policyCriteria.put("SPL_CHAR_COUNT", 1);
      policyCriteria.put("LOWERCASE_UPPERCASE_COUNT", 1);
      policyCriteria.put("NUMERICAL_COUNT", 1);
      passwordPolicy.put("POLICY_CRITERIA_FIELDS", policyCriteria);
      return passwordPolicy;
   }

   @Override
   public boolean hideUndelegatedComponents(Long userId) {
      return false;
   }

   @Override
   public boolean isProductSupported(Long productId) {
      return true;
   }
}
