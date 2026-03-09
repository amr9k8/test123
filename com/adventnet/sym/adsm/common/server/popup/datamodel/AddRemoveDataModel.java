package com.adventnet.sym.adsm.common.server.popup.datamodel;

import java.util.ArrayList;
import java.util.Hashtable;

public interface AddRemoveDataModel {
   ArrayList getAvailableColumnList();

   ArrayList getSelectedColumnList();

   Hashtable getInputSpecificDetails();

   String getAvailableColumnName();

   String getSelectedColumnName();
}
