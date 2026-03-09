package com.adventnet.sym.adsm.common.webclient.graphs;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.layout.ComponentGenerator;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.ChartUtilities;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.entity.StandardEntityCollection;
import org.jfree.chart.imagemap.ImageMapUtilities;
import org.jfree.chart.labels.StandardPieSectionLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot3D;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer3D;
import org.jfree.data.category.CategoryDataset;
import org.jfree.data.general.PieDataset;
import org.json.JSONObject;

public class GraphGenerator implements ComponentGenerator {
   private String imageUrl = null;
   private String imageFormat = "png";
   private String tmpFolder = "resources" + File.separator + "charts";

   public void setTempFolder(String tmpFolder) {
      this.tmpFolder = tmpFolder;
   }

   public void setImageFormat(String format) {
      this.imageFormat = format;
   }

   private String getImageLocation() throws Exception {
      this.imageUrl = new String(".." + File.separator + "webapps" + File.separator + "adssp" + File.separator + this.tmpFolder);
      File dir = new File(this.imageUrl);

      try {
         if (!dir.exists()) {
            boolean check = dir.mkdir();
            if (!check) {
               throw new Exception(
                  "Folder Cannot Created:\n Possible Errors:1. User not having permission to create folder.\n 2. No space to create new folder. "
               );
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return this.imageUrl;
   }

   public JSONObject generate(JSONObject dataModel, ADSResourceBundle... rb) throws Exception {
      JSONObject imageDetails = new JSONObject();
      JFreeChart chart = null;
      DataSetProducer dataSetProducer = new DataSetProducer();

      try {
         JSONObject graphModel = dataModel.getJSONObject("GRAPH_MODEL");
         String graphType = graphModel.optString("GRAPH_TYPE", null);
         String imageLocation = this.getImageLocation();
         boolean enableToolTip = Boolean.parseBoolean(graphModel.optString("ENABLE_TOOLTIP", null));
         boolean enableUrl = Boolean.parseBoolean(graphModel.optString("ENABLE_URL", null));
         boolean enableLabel = Boolean.parseBoolean(graphModel.optString("ENABLE_LABEL", null));
         if (graphType.equals("Pie")) {
            PieDataset ds = dataSetProducer.producePieDataset(dataModel);
            chart = ChartFactory.createPieChart3D(graphModel.optString("GRAPH_TITLE", null), ds, false, enableToolTip, enableUrl);
            GraphCustomization.customizePieCharts(chart);
            PiePlot3D piePlot3D = (PiePlot3D)chart.getPlot();
            piePlot3D.setLabelGenerator(enableLabel ? new StandardPieSectionLabelGenerator() : null);
            piePlot3D.setToolTipGenerator(new ToolTipGenerator());
            piePlot3D.setURLGenerator(new URLGenerator(dataModel));
         } else if (graphType.equals("Bar")) {
            CategoryDataset ds = dataSetProducer.produceBarDataset(dataModel);
            chart = ChartFactory.createBarChart3D(
               graphModel.optString("GRAPH_TITLE", null),
               graphModel.optString("X_AXIS_LABEL", null),
               graphModel.optString("Y_AXIS_LABEL", null),
               ds,
               PlotOrientation.VERTICAL,
               false,
               enableToolTip,
               enableUrl
            );
            GraphCustomization.customizeBarCharts(chart);
            CategoryPlot plot = chart.getCategoryPlot();
            BarRenderer3D renderer = (BarRenderer3D)plot.getRenderer();
            renderer.setToolTipGenerator(new ToolTipGenerator());
            renderer.setItemURLGenerator(new URLGenerator(dataModel));
         } else if (graphType.equals("HorizontalBar")) {
            CategoryDataset ds = dataSetProducer.produceBarDataset(dataModel);
            chart = ChartFactory.createBarChart3D(
               graphModel.optString("GRAPH_TITLE", null),
               graphModel.optString("X_AXIS_LABEL", null),
               graphModel.optString("Y_AXIS_LABEL", null),
               ds,
               PlotOrientation.HORIZONTAL,
               false,
               enableToolTip,
               enableUrl
            );
            GraphCustomization.customizeBarCharts(chart);
            CategoryPlot plot = chart.getCategoryPlot();
            BarRenderer3D renderer = (BarRenderer3D)plot.getRenderer();
            renderer.setToolTipGenerator(new ToolTipGenerator());
            renderer.setItemURLGenerator(new URLGenerator(dataModel));
         }

         ChartRenderingInfo info = new ChartRenderingInfo(new StandardEntityCollection());
         String chartName = graphModel.optString("GRAPH_NAME", null)
            + "_"
            + graphType
            + "_"
            + graphModel.optString("DOMAIN_NAME", null)
            + "_"
            + graphModel.optString("DURATION", null)
            + "."
            + this.imageFormat;
         File imageFile = new File(imageLocation + File.separator + chartName);
         if (FileUtil.isWritePermitted(imageFile.getCanonicalPath(), WHITE_LISTED_FILE_PATHS.GRAPH_GENERATOR)) {
            imageFile.delete();
         }

         int width = graphModel.getInt("WIDTH");
         int height = graphModel.getInt("HEIGHT");
         if (this.imageFormat.equalsIgnoreCase("jpg") || this.imageFormat.equalsIgnoreCase("jpeg")) {
            ChartUtilities.saveChartAsJPEG(imageFile, chart, width, height, info);
         } else if (this.imageFormat.equalsIgnoreCase("png")) {
            ChartUtilities.saveChartAsPNG(imageFile, chart, width, height, info);
         }

         if (enableToolTip) {
            String imageMap = ImageMapUtilities.getImageMap(chartName, info);
            imageDetails.put("IMAGE_TOOLTIP", imageMap);
         }

         imageDetails.put("IMAGE_NAME", chartName);
         imageDetails.put("IMAGE_SRC", this.tmpFolder + "/" + chartName);
         imageDetails.put("LEGEND_ITEM", dataModel.getJSONObject("GRAPH_DATA"));
         return imageDetails;
      } catch (Exception var18) {
         var18.printStackTrace();
         throw new Exception(var18);
      }
   }
}
