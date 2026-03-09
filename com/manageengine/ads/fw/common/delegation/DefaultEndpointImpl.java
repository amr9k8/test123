package com.manageengine.ads.fw.common.delegation;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.List;

public class DefaultEndpointImpl implements EndpointInterface {
   @Override
   public String getEndpointName() {
      return "DEFAULT";
   }

   @Override
   public Criteria getAdsLayoutTabsCriteria(List<String> tableList, Criteria criteria) {
      criteria = criteria.and(new Criteria(Column.getColumn("ADSEndpoints", "ENDPOINT_NAME"), this.getEndpointName(), 0));
      tableList.add("ADSEndpoints");
      tableList.add("FwLayoutTabsVsEndpoints");
      return criteria;
   }

   @Override
   public Criteria getAdsTabTemplatesCriteria(List<String> tableList, Criteria criteria) {
      criteria = new Criteria(Column.getColumn("ADSEndpoints", "ENDPOINT_NAME"), this.getEndpointName(), 0);
      tableList.add("ADSEndpoints");
      tableList.add("FwTabTemplatesVsEndpoints");
      return criteria;
   }

   @Override
   public Criteria getComponentCriteria(List<String> tableList, Criteria criteria) {
      criteria = criteria.and(new Criteria(Column.getColumn("ADSEndpoints", "ENDPOINT_NAME"), this.getEndpointName(), 0));
      tableList.add("ADSEndpoints");
      tableList.add("FwComponentVsEndpoints");
      return criteria;
   }

   @Override
   public void addFwLayoutTabsVsEndpoints(Object tabId, DataObject dataobject) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSEndpoints"));
      selectQuery.addSelectColumn(Column.getColumn("ADSEndpoints", "ENDPOINT_ID"));
      Criteria criteria = new Criteria(Column.getColumn("ADSEndpoints", "ENDPOINT_NAME"), this.getEndpointName(), 0);
      selectQuery.setCriteria(criteria);
      DataObject dObj = CommonUtil.getPersistence().get(selectQuery);
      Row r = new Row("FwLayoutTabsVsEndpoints");
      r.set("TAB_ID", tabId);
      r.set("ENDPOINT_ID", dObj.getFirstRow("ADSEndpoints").get("ENDPOINT_ID"));
      dataobject.addRow(r);
   }

   @Override
   public Long getEndpointId() throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSEndpoints"));
      selectQuery.addSelectColumn(Column.getColumn("ADSEndpoints", "ENDPOINT_ID"));
      Criteria criteria = new Criteria(Column.getColumn("ADSEndpoints", "ENDPOINT_NAME"), this.getEndpointName(), 0);
      selectQuery.setCriteria(criteria);
      DataObject dObj = CommonUtil.getPersistence().get(selectQuery);
      return (Long)dObj.getFirstRow("ADSEndpoints").get("ENDPOINT_ID");
   }
}
