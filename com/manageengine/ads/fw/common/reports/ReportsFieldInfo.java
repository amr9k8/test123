package com.manageengine.ads.fw.common.reports;

import java.util.ArrayList;

public class ReportsFieldInfo {
   private Long fieldId = null;
   private String fieldKey = null;
   private String displayName = null;
   private Integer fieldTypeClientID = null;
   private Integer runTimeTypeClientID = null;
   private String aggregationType = null;
   private String iconStyle = null;
   private String colorStyle = null;
   private Long redirectingReportID = null;
   private boolean isPredefined;
   private boolean isEnabled;
   private boolean isClickable = true;
   private Integer size;
   private String sortType;
   private boolean isMandatory;
   private boolean isFilterable = true;
   private boolean isSearchable;
   private boolean isHidden;
   private boolean alwaysFetchData;
   private boolean isExcludedInExport;
   private String customExpression = null;
   private String colorCode = null;
   private ArrayList<ReportValueInfo> reportViewDataRepValue;
   private boolean isSortable = true;
   private boolean isAggregatable = true;

   public Long getFieldId() {
      return this.fieldId;
   }

   public void setFieldId(Long fieldId) {
      this.fieldId = fieldId;
   }

   public String getFieldKey() {
      return this.fieldKey;
   }

   public void setFieldKey(String fieldKey) {
      this.fieldKey = fieldKey;
   }

   public String getDisplayName() {
      return this.getDisplayName(false);
   }

   public String getDisplayName(boolean returnOriginalValue) {
      return !returnOriginalValue && this.displayName == null ? this.fieldKey : this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public Integer getFieldTypeClientID() {
      return this.fieldTypeClientID;
   }

   public void setFieldTypeClientID(Integer fieldTypeClientID) {
      this.fieldTypeClientID = fieldTypeClientID;
   }

   public Integer getRunTimeTypeClientID() {
      return this.runTimeTypeClientID;
   }

   public void setRunTimeTypeClientID(Integer runTimeTypeClientID) {
      this.runTimeTypeClientID = runTimeTypeClientID;
   }

   public boolean isPredefined() {
      return this.isPredefined;
   }

   public void setPredefined(boolean predefined) {
      this.isPredefined = predefined;
   }

   public boolean isEnabled() {
      return this.isEnabled;
   }

   public void setEnabled(boolean showField) {
      this.isEnabled = showField;
   }

   public boolean isClickable() {
      return this.isClickable;
   }

   public boolean isSortable() {
      return this.isSortable;
   }

   public boolean isAggregatable() {
      return this.isAggregatable;
   }

   public void setClickable(boolean clickable) {
      this.isClickable = clickable;
   }

   public void setSortable(boolean sortable) {
      this.isSortable = sortable;
   }

   public void setAggregatable(boolean aggregatable) {
      this.isAggregatable = aggregatable;
   }

   public void setAggregationType(String aggregationType) {
      this.aggregationType = aggregationType;
   }

   public String getAggregationType() {
      return this.aggregationType;
   }

   public String getIconStyle() {
      return this.iconStyle;
   }

   public void setIconStyle(String iconStyle) {
      this.iconStyle = iconStyle;
   }

   public String getColorStyle() {
      return this.colorStyle;
   }

   public void setColorStyle(String colorStyle) {
      this.colorStyle = colorStyle;
   }

   public Long getRedirectingReportID() {
      return this.redirectingReportID;
   }

   public void setRedirectingReportID(Long redirectingReportID) {
      this.redirectingReportID = redirectingReportID;
   }

   public void setSize(Integer size) {
      this.size = size;
   }

   public Integer getSize() {
      return this.size;
   }

   public void setSortType(String sortType) {
      this.sortType = sortType;
   }

   public String getSortType() {
      return this.sortType;
   }

   public boolean isFilterable() {
      return this.isFilterable;
   }

   public void setFilterable(boolean filterable) {
      this.isFilterable = filterable;
   }

   public void setSearchable(boolean searchable) {
      this.isSearchable = searchable;
   }

   public boolean isSearchable() {
      return this.isSearchable;
   }

   public void setHidden(boolean pseudo) {
      this.isHidden = pseudo;
   }

   public boolean isHidden() {
      return this.isHidden;
   }

   public void shouldDataBeFetchedAlways(boolean value) {
      this.alwaysFetchData = value;
   }

   public boolean isDataBeFetchedAlways() {
      return this.alwaysFetchData;
   }

   public boolean isMandatory() {
      return this.isMandatory;
   }

   public void setMandatory(boolean mandatory) {
      this.isMandatory = mandatory;
   }

   public boolean isExcludedInExport() {
      return this.isExcludedInExport;
   }

   public void setExcludedInExport(boolean excludedInExport) {
      this.isExcludedInExport = excludedInExport;
   }

   public String getCustomExpression() {
      return this.customExpression;
   }

   public void setCustomExpression(String customExpression) {
      this.customExpression = customExpression;
   }

   public void setReportViewDataRep(ArrayList<ReportValueInfo> valueInfo) {
      this.reportViewDataRepValue = valueInfo;
   }

   public ArrayList<ReportValueInfo> getReportViewDataRep() {
      return this.reportViewDataRepValue;
   }

   public String getColorCode() {
      return this.colorCode;
   }

   public void setColorCode(String colorCode) {
      this.colorCode = colorCode;
   }
}
