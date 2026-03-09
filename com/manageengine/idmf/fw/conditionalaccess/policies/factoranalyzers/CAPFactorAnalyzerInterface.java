package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.Properties;
import org.json.JSONObject;

public interface CAPFactorAnalyzerInterface {
   JSONObject getConfigurationDetails();

   JSONObject getConditionDetails();

   Object createCondition(DataObject var1, JSONObject var2) throws DataAccessException;

   boolean isMatches();

   Integer getFactorTagId();

   void setUsageStatisticsData(Properties var1);
}
