package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import java.util.Properties;
import org.json.JSONObject;

public class CAPLoopBackAddressAnalyzer implements CAPFactorAnalyzerInterface {
   private Integer factorTagId;

   public CAPLoopBackAddressAnalyzer(Integer factorTagId) {
      this.factorTagId = factorTagId;
   }

   @Override
   public JSONObject getConfigurationDetails() {
      return null;
   }

   @Override
   public JSONObject getConditionDetails() {
      return null;
   }

   @Override
   public Object createCondition(DataObject dataObject, JSONObject details) throws DataAccessException {
      return null;
   }

   @Override
   public boolean isMatches() {
      return CAPUtil.isLoopBackAddress();
   }

   @Override
   public Integer getFactorTagId() {
      return null;
   }

   @Override
   public void setUsageStatisticsData(Properties usageProp) {
   }
}
