package com.manageengine.ads.fw.common.export.servlet;

import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ExportServlet extends HttpServlet {
   protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      String operation = req.getParameter("mTCall");
      if (operation != null) {
         switch (operation) {
            case "DOWNLOAD_EXPORT":
            case "downloadExport":
               ExportAPI.getInstance().downloadExport(req, resp);
               return;
            case "GET_EXPORT_SETTINGS":
            case "getExportSettings":
               ExportAPI.getInstance().getExportSettings(req, resp);
         }
      }
   }

   protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      String operation = req.getParameter("mTCall");
      if (operation != null) {
         switch (operation) {
            case "EXPORT_DATA":
            case "exportData":
               ExportAPI.getInstance().exportData(req, resp);
               break;
            case "EXPORT_HISTORY":
            case "exportHistory":
               ExportAPI.getInstance().exportHistory(req, resp);
               break;
            case "REMOVE_EXPORT":
            case "removeExport":
               ExportAPI.getInstance().removeExport(req, resp);
               break;
            case "REMOVE_ALL_EXPORT":
            case "removeAllExport":
               ExportAPI.getInstance().removeAllExport(req, resp);
               break;
            case "CANCEL_EXPORT":
            case "cancelExport":
               ExportAPI.getInstance().cancelExport(req, resp);
               break;
            case "DOWNLOAD_EXPORT":
            case "downloadExport":
               ExportAPI.getInstance().downloadExport(req, resp);
               return;
            case "GET_EXPORT_SETTINGS":
            case "getExportSettings":
               ExportAPI.getInstance().getExportSettings(req, resp);
               break;
            case "SAVE_EXPORT_SETTING":
            case "saveExportSettings":
               ExportAPI.getInstance().saveExportSettings(req, resp);
               return;
         }
      }
   }
}
