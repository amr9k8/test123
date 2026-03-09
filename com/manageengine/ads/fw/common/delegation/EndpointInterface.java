package com.manageengine.ads.fw.common.delegation;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.List;

public interface EndpointInterface {
   String getEndpointName();

   Criteria getAdsLayoutTabsCriteria(List<String> var1, Criteria var2);

   Criteria getAdsTabTemplatesCriteria(List<String> var1, Criteria var2);

   Criteria getComponentCriteria(List<String> var1, Criteria var2);

   void addFwLayoutTabsVsEndpoints(Object var1, DataObject var2) throws Exception;

   Long getEndpointId() throws DataAccessException;
}
