package com.manageengine.ads.fw.common.layout.webTab;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.util.CommonUtil;

public class WebTabUtil {
   public static String getWebTabName(Object webTabId) throws DataAccessException {
      return getWebTabName(Long.parseLong(webTabId.toString()));
   }

   public static String getWebTabName(Long webTabId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwWebTabs"));
      query.addSelectColumn(Column.getColumn("FwWebTabs", "TAB_ID"));
      query.addSelectColumn(Column.getColumn("FwWebTabs", "TAB_NAME"));
      query.setCriteria(new Criteria(Column.getColumn("FwWebTabs", "TAB_ID"), webTabId, 0));
      DataObject dobj = CommonUtil.getPersistence().get(query);
      return (String)dobj.getFirstValue("FwWebTabs", "TAB_NAME");
   }
}
