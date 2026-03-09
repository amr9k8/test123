package com.manageengine.ads.fw.popup.datamodel;

import java.util.ArrayList;
import java.util.Properties;

public class DropDownDataModel implements DataModel {
   private ArrayList list;
   private String listHeader;
   private String onChangeListener;
   private String listId;

   public void initModel(Properties prop) {
      this.setList((ArrayList)prop.get("LIST"));
      this.setHeaderName((String)prop.get("LIST_HEADER"));
      this.setOnChangeListener((String)prop.get("CHANGE_LISTENER"));
      this.setListId((String)prop.get("ID"));
   }

   public ArrayList getList() {
      return this.list;
   }

   public String getHeaderName() {
      return this.listHeader;
   }

   public String getOnChangeListener() {
      return this.onChangeListener;
   }

   public String getListId() {
      return this.listId;
   }

   public void setList(ArrayList list) {
      this.list = list;
   }

   public void setHeaderName(String headerName) {
      this.listHeader = headerName;
   }

   public void setOnChangeListener(String onChangeListener) {
      this.onChangeListener = onChangeListener;
   }

   public void setListId(String listId) {
      this.listId = listId;
   }
}
