package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface CAPDevicesAPI {
   String SEARCH_DATA = "SEARCH_DATA";
   String SORT_DATA = "SORT_DATA";
   String SORT_COLUMN = "SORT_COLUMN";
   String IS_ASCENDING = "IS_ASCENDING";
   String SHOW_DIRECTORY_SELECTION = "SHOW_DIRECTORY_SELECTION";
   String DIRECTORY_LIST_DISP_PROP = "DIRECTORY_LIST_DISP_PROP";
   String DIRECTORY_LIST_VALUE_PROP = "DIRECTORY_LIST_VALUE_PROP";
   String DIRECTORY_LIST = "DIRECTORY_LIST";
   String COLUMN_NAME = "COLUMN_NAME";
   String COLUMN_DISP_NAME = "COLUMN_DISP_NAME";
   String SEARCHABLE = "SEARCHABLE";
   String SORTABLE = "SORTABLE";
   String SELECT_COLUMN = "SELECT_COLUMN";

   boolean isAccessRestrictionEnabled();

   void storeSelectedDevices(Object var1, DataObject var2, JSONObject var3) throws DataAccessException;

   JSONObject getSelectedDevices(Object var1);

   int getSelectedDevicesCount(Object var1);

   boolean isDeviceMapped(Object var1, String var2, HttpServletRequest var3);

   JSONObject getDevicesViewData();

   JSONObject getDevicesReportData(String var1, JSONObject var2);
}
