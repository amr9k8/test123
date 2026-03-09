package com.adventnet.sym.adsm.common.server.popup.datamodel;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;

public class PopupAddRemoveDataModel implements DataModel, AddRemoveDataModel {
   private ArrayList availableColumnList;
   private ArrayList selectedColumnList;
   private String availableColumnName;
   private String selectedColumnName;
   Hashtable inputSpecificDetails = new Hashtable();

   public PopupAddRemoveDataModel() {
      this.availableColumnList = new ArrayList();
      this.selectedColumnList = new ArrayList();
   }

   public void initModel(Properties prop) {
      this.setAvailableColumnList((ArrayList)prop.get("availableColumnList"));
      this.setSelectedColumnList((ArrayList)prop.get("selectedColumnList"));
      this.setInputSpecificDetails((Hashtable)prop.get("inputSpecificDetails"));
      this.setAvailableColumnName((String)prop.get("availableColumnName"));
      this.setSelectedColumnName((String)prop.get("selectedColumnName"));
   }

   @Override
   public ArrayList getAvailableColumnList() {
      return this.availableColumnList;
   }

   public void setAvailableColumnList(ArrayList availableColumnList) {
      this.availableColumnList = availableColumnList;
   }

   @Override
   public ArrayList getSelectedColumnList() {
      return this.selectedColumnList;
   }

   public void setSelectedColumnList(ArrayList selectedColumnList) {
      this.selectedColumnList = selectedColumnList;
   }

   @Override
   public String getAvailableColumnName() {
      return this.availableColumnName;
   }

   public void setAvailableColumnName(String availableColumnName) {
      this.availableColumnName = availableColumnName;
   }

   @Override
   public String getSelectedColumnName() {
      return this.selectedColumnName;
   }

   public void setSelectedColumnName(String selectedColumnName) {
      this.selectedColumnName = selectedColumnName;
   }

   @Override
   public Hashtable getInputSpecificDetails() {
      return this.inputSpecificDetails;
   }

   public void setInputSpecificDetails(Hashtable inputSpecificDetails) {
      this.inputSpecificDetails = inputSpecificDetails;
   }
}
