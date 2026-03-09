package com.manageengine.adssp.client.i18n;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.security.SecureRandom;
import java.text.AttributedString;
import javax.imageio.ImageIO;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class CaptchaServlet extends HttpServlet {
   public static final String SIMPLE_CAPCHA_SESSION_KEY = "SIMPLE_CAPCHA_SESSION_KEY";
   private SecureRandom generator = new SecureRandom();

   private void shear(Graphics g, int w1, int h1, Color color) {
      this.shearX(g, w1, h1, color);
      this.shearY(g, w1, h1, color);
   }

   public void shearX(Graphics g, int w1, int h1, Color color) {
      int period = this.generator.nextInt(10) + 5;
      boolean borderGap = false;
      int frames = 15;
      int phase = this.generator.nextInt(5) + 2;

      for (int i = 0; i < h1; i++) {
         double d = (period >> 1) * Math.sin((double)i / period + (Math.PI * 2) * phase / frames);
         g.copyArea(0, i, w1, 1, (int)d, 0);
         if (borderGap) {
            g.setColor(color);
            g.drawLine((int)d, i, 0, i);
            g.drawLine((int)d + w1, i, w1, i);
         }
      }
   }

   public void shearY(Graphics g, int w1, int h1, Color color) {
      int period = this.generator.nextInt(30) + 10;
      boolean borderGap = true;
      int frames = 15;
      int phase = 7;

      for (int i = 0; i < w1; i++) {
         double d = (period >> 1) * Math.sin((double)i / period + (Math.PI * 2) * phase / frames);
         g.copyArea(i, 0, 1, h1, 0, (int)d);
         if (borderGap) {
            g.setColor(color);
            g.drawLine(i, (int)d, i, 0);
            g.drawLine(i, (int)d + h1, i, h1);
         }
      }
   }

   private void drawThickLine(Graphics g, int x1, int y1, int x2, int y2, int thickness, Color c) {
      g.setColor(c);
      int dX = x2 - x1;
      int dY = y2 - y1;
      double lineLength = Math.sqrt(dX * dX + dY * dY);
      double scale = thickness / (2.0 * lineLength);
      double ddx = -scale * dY;
      double ddy = scale * dX;
      ddx += ddx > 0.0 ? 0.5 : -0.5;
      ddy += ddy > 0.0 ? 0.5 : -0.5;
      int dx = (int)ddx;
      int dy = (int)ddy;
      int[] xPoints = new int[4];
      int[] yPoints = new int[4];
      xPoints[0] = x1 + dx;
      yPoints[0] = y1 + dy;
      xPoints[1] = x1 - dx;
      yPoints[1] = y1 - dy;
      xPoints[2] = x2 - dx;
      yPoints[2] = y2 - dy;
      xPoints[3] = x2 + dx;
      yPoints[3] = y2 + dy;
      g.fillPolygon(xPoints, yPoints, 4);
   }

   protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      int ImageWidth = 200;
      int ImageHeight = 70;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(req);
      String captchatext = rb.getString("adssp.captcha.text_captcha_text").trim();
      String ua = req.getHeader("User-Agent").toLowerCase();
      if (ua.indexOf("mobile") != -1) {
         ImageWidth = 300;
         ImageHeight = 80;
      }

      String audioCaptchaStatus = (String)req.getSession().getAttribute("audioCaptchaStatus");
      if (ua.indexOf("mac") != -1
         && ua.indexOf("safari") == -1
         && ua.indexOf("chrome") == -1
         && ua.indexOf("firefox") == -1
         && ua.indexOf("mobile") == -1
         && ua.indexOf("edge") == -1
         && ua.indexOf("MSIE") == -1) {
         req.getSession().setAttribute("audioCaptchaStatus", "false");
      } else {
         if (audioCaptchaStatus == null) {
            audioCaptchaStatus = ADSSPPersUtil.getSyMParameter("audioCaptcha");
            req.getSession().setAttribute("audioCaptchaStatus", audioCaptchaStatus);
         }

         if ("true".equalsIgnoreCase(audioCaptchaStatus)) {
            captchatext = rb.getString("adssp.captcha.audio_captcha_text").trim();
         }
      }

      int car = captchatext.length() - 1;
      String text = "";

      for (int i = 0; i < 6; i++) {
         text = text + captchatext.charAt(this.generator.nextInt(car) + 1);
      }

      req.getSession().setAttribute("SIMPLE_CAPCHA_SESSION_KEY", text);
      BufferedImage bi = new BufferedImage(ImageWidth + 0, ImageHeight + 5, 13);
      Graphics2D graphics = bi.createGraphics();
      graphics.fillRect(0, 0, bi.getWidth(), bi.getHeight());
      graphics.setColor(new Color(73, 94, 110));
      new AttributedString(text);
      TextLayout textTl = new TextLayout(
         text, new Font("Times New Roman", 0, req.getParameter("isLoginPage") != null ? 60 : 45), new FontRenderContext(null, true, false)
      );
      AffineTransform textAt = graphics.getTransform();
      textTl.draw(graphics, 4.0F, 60.0F);
      int w = bi.getWidth();
      int h = bi.getHeight();
      this.shear(graphics, w, h, Color.white);
      int y1 = this.generator.nextInt(ImageHeight) + 1;
      if (y1 < 30 || y1 > 70) {
         y1 = 51;
      }

      int y2 = this.generator.nextInt(ImageHeight) + 1;
      if (y2 < 30 || y1 > 70) {
         int var21 = 55;
      }

      resp.setContentType("image/jpeg");
      ImageIO.write(bi, "jpeg", resp.getOutputStream());
   }
}
