package com.manageengine.ads.fw.dashboard.constants;

import java.util.ArrayList;
import java.util.Arrays;
import org.json.JSONArray;

public class ChartConstants {
   public static final JSONArray CHART_COLORS = new JSONArray()
      .put("#0091CC")
      .put("#AA24F1")
      .put("#FFB738")
      .put("#00D0A1")
      .put("#ED3DBB")
      .put("#08AC3F")
      .put("#DB3E45")
      .put("#A5D8FC")
      .put("#00CCE9")
      .put("#FFA412")
      .put("#816EC2")
      .put("#D300ED")
      .put("#FF49CE")
      .put("#1DCB92")
      .put("#F3C100")
      .put("#8B5158")
      .put("#484848");
   public static final String PLOT_OPTIONS = "plotOptions";
   public static final String EMPTY_STATE = "handleEmptyState";
   public static final String SERIES = "series";
   public static final String TYPE = "TYPE";
   public static final String STYLE = "style";
   public static final String TITLE = "title";
   public static final String CREDITS = "credits";
   public static final String YAXIS = "yAxis";
   public static final String IS_LOGARITHMIC = "IS_LOGARITHMIC";
   public static final String LOGARITHMIC = "logarithmic";
   public static final String CHART = "chart";
   public static final String CHART_COLOR = "CHART_COLOR";
   public static final String SHOW_IN_LEGEND = "showInLegend";
   public static final String COLOR = "color";
   public static final String ZOOM_TYPE = "zoomType";
   public static final String XY_TYPE = "xy";
   public static final String BACKGROUND_COLOR = "backgroundColor";
   public static final String TRANSPARENT = "transparent";
   public static final String BAR = "bar";
   public static final String DATA_LABELS = "dataLabels";
   public static final String COLUMN = "column";
   public static final String PIE = "pie";
   public static final String MARGIN_TOP = "itemMarginTop";
   public static final String MARGIN_LEFT = "itemMarginLeft";
   public static final String MARGIN_BOTTOM = "itemMarginBottom";
   public static final String MARGIN_RIGHT = "itemMarginRight";
   public static final String LEGEND = "legend";
   public static final String LAYOUT = "layout";
   public static final String VERTICAL = "vertical";
   public static final String VERTICAL_ALIGN = "verticalAlign";
   public static final String MIDDLE = "middle";
   public static final String ALIGN = "align";
   public static final String RIGHT = "right";
   public static final String X_AXIS = "xAxis";
   public static final String CATEGORIES = "categories";
   public static final String ALLOW_POINT_SELECT = "allowPointSelect";
   public static final String CURSOR = "cursor";
   public static final String POINTER = "pointer";
   public static final String ENABLED = "enabled";
   public static final String COLORS = "colors";
   public static final String INNER_SIZE = "innerSize";
   public static final String DISPLAY = "display";
   public static final String NONE = "none";
   public static final String DONUT = "donut";
   public static final String CHART_COMPONENT = "chart-component";
   public static final String COLOR_BY_POINT = "colorByPoint";
   public static final String GRAPH_TYPE = "type";
   public static final ArrayList<String> CHART_TYPES = new ArrayList<>(Arrays.asList("bar", "column", "pie", "donut", "area", "line"));
}
