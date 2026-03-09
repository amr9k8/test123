package com.manageengine.ads.fw.common.search.export;

import com.lowagie.text.pdf.PdfPageEvent;
import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import com.manageengine.ads.fw.common.export.itext.design.DefaultPageEventHandler;
import com.manageengine.ads.fw.common.export.itext.design.ITextDesign;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

public class SearchExportData extends ExportData {
   public static final String HEADER_FIELD = "FIELD";
   public static final String HEADER_COUNT = "COUNT";
   public static final String HEADER_PERCENT = "PERCENT";
   public static final String HEADER_MESSAGE = "message";
   private static final String TITLE_GRAPH = "ads.export.title.graph";
   private static final String TITLE_SEARCH_RESULTS = "ads.export.title.search_results";
   private static final String TITLE_TOP_RESULTS = "ads.top.values";
   private static final String TITLE_LEAST_RESULTS = "ads.least.values";
   private List<ExportItem> exportItems;

   @Override
   public List<ExportItem> getExportItems() throws Exception {
      if (this.exportItems == null) {
         JSONObject exportDetails = ObjectFactory.getInstance().getExportAdapter().getExportParams(this.getExportId());
         this.exportItems = new ArrayList<>();
         if (exportDetails.has("VIEWFIELD")) {
            this.exportItems.add(this.getTopAndLeastDataExportItem(1, exportDetails, true));
            this.exportItems.add(this.getTopAndLeastDataExportItem(2, exportDetails, false));
         } else {
            if (!"csv".equals(exportDetails.optString("EXPORT_TYPE"))) {
               this.exportItems.add(this.getGraphDataExportItem(1, exportDetails));
            }

            this.exportItems.add(this.getTableDataExportItem(2, exportDetails));
         }
      }

      return this.exportItems;
   }

   @Override
   public ITextDesign getDesign() {
      return new DefaultITextDesign() {
         @Override
         public PdfPageEvent getPageEventHandler(JSONObject params) {
            return new DefaultPageEventHandler(this.font, params.optString("reportName"), SearchExportData.this.generationTime);
         }
      };
   }

   private ExportItem getTopAndLeastDataExportItem(int id, JSONObject exportDetails, boolean isTopData) throws Exception {
      TopAndLeastModelDataList topAndLeastModelDataList = new TopAndLeastModelDataList(exportDetails, isTopData);
      DataSource dataSource = new ListDataSource();
      dataSource.init(id, this.getExportId(), topAndLeastModelDataList);
      JSONObject headers = new JSONObject();
      headers.put("1", "FIELD");
      headers.put("2", "COUNT");
      headers.put("3", "PERCENT");
      ExportItem exportItem = new ExportItem();
      exportItem.setDataSource(dataSource);
      exportItem.setTitle(isTopData ? this.i18nText("ads.top.values") : this.i18nText("ads.least.values"));
      exportItem.setType("ITEM_TABLE");
      exportItem.setParams(new JSONObject().put("headers", headers));
      return exportItem;
   }

   private ExportItem getTableDataExportItem(int id, JSONObject exportDetails) throws Exception {
      TableModelDataList tableModelDataList = new TableModelDataList(id, exportDetails);
      DataSource dataSource = SearchDataFactory.getSearchExportDataSourceImpl(true);
      dataSource.init(id, this.getExportId(), tableModelDataList);
      JSONObject headers = new JSONObject();
      headers.put("1", "message");
      ExportItem exportItem = new ExportItem();
      exportItem.setDataSource(dataSource);
      exportItem.setTitle(this.i18nText("ads.export.title.search_results"));
      exportItem.setType("ITEM_TABLE");
      exportItem.setParams(new JSONObject().put("headers", headers));
      return exportItem;
   }

   private ExportItem getGraphDataExportItem(int id, JSONObject exportDetails) throws Exception {
      GraphModelDataList graphModelDataList = new GraphModelDataList(exportDetails);
      DataSource dataSource = new ListDataSource();
      dataSource.init(id, this.getExportId(), graphModelDataList);
      ExportItem exportItem = new ExportItem();
      exportItem.setDataSource(dataSource);
      exportItem.setTitle(this.i18nText("ads.export.title.graph"));
      exportItem.setType("ITEM_IMAGE");
      exportItem.setParams(new JSONObject());
      return exportItem;
   }

   private String i18nText(String text) throws Exception {
      return I18N.getInstance().getBundle().handleGetObject(text).toString();
   }
}
