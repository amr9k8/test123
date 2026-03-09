package com.manageengine.ads.fw.captcha;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Servlet;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import nl.captcha.Captcha;
import nl.captcha.Captcha.Builder;
import nl.captcha.backgrounds.GradiatedBackgroundProducer;
import nl.captcha.gimpy.FishEyeGimpyRenderer;
import nl.captcha.noise.CurvedLineNoiseProducer;
import nl.captcha.servlet.CaptchaServletUtil;
import nl.captcha.text.renderer.DefaultWordRenderer;
import org.json.JSONObject;

public class CaptchaProvider extends HttpServlet implements Servlet {
   public static final String SIMPLE_CAPTCHA_SESSION_KEY = "SIMPLE_CAPTCHA_SESSION_KEY";
   private static Logger out = Logger.getLogger("ADSLogger");

   public void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String ua = request.getHeader("User-agent").toLowerCase();
         String captchaText = rb.getString("ads.captcha.text_captcha_text");
         String audioCaptchaStatus = request.getParameter("audioCaptchaStatus");
         if (ua.indexOf("mac") != -1
            && ua.indexOf("safari") == -1
            && ua.indexOf("chrome") == -1
            && ua.indexOf("firefox") == -1
            && ua.indexOf("mobile") == -1
            && ua.indexOf("edge") == -1
            && ua.indexOf("MSIE") == -1) {
            request.getSession().setAttribute("audioCaptchaStatus", "false");
         } else {
            if (audioCaptchaStatus == null) {
               audioCaptchaStatus = String.valueOf(CaptchaUtil.getCaptchaParam("IS_AUDIO_CAPTCHA_ENABLED"));
               request.getSession().setAttribute("audioCaptchaStatus", audioCaptchaStatus);
            }

            if ("true".equalsIgnoreCase(audioCaptchaStatus)) {
               captchaText = rb.getString("ads.captcha.audio_captcha_text").trim();
            }
         }

         List<Color> COLOR = CaptchaUtil.setCaptchaColors(CaptchaUtil.getCaptchaColors());
         List<Font> FONT = CaptchaUtil.setCaptchaFont(CaptchaUtil.getCaptchaFonts());
         DefaultWordRenderer wordRenderer = new DefaultWordRenderer(COLOR, FONT);
         JSONObject captchaConfig = CaptchaUtil.getCaptchaSettings();
         Builder captchaBuilder = new Builder(captchaConfig.getInt("IMAGE_WIDTH"), captchaConfig.getInt("IMAGE_HEIGHT"));
         int noiseIntensity = captchaConfig.getInt("NOISE_LEVEL");

         for (int i = 0; i < noiseIntensity; i++) {
            captchaBuilder.addNoise(new CurvedLineNoiseProducer());
         }

         if (captchaConfig.optBoolean("IS_BG_APPLIED")) {
            captchaBuilder.addBackground(new GradiatedBackgroundProducer());
         }

         Color transparent = new Color(0.0F, 0.0F, 0.0F, 0.0F);
         Captcha captcha = captchaBuilder.addText(new CaptchaTextProducer(captchaConfig.getInt("CAPTCHA_LENGTH"), captchaText), wordRenderer)
            .gimp(new FishEyeGimpyRenderer(transparent, transparent))
            .build();
         String renderedCaptcha = CaptchaTextProducer.renderedText;
         request.getSession().setAttribute("SIMPLE_CAPTCHA_SESSION_KEY", renderedCaptcha);
         CaptchaServletUtil.writeImage(response, captcha.getImage());
      } catch (Exception var16) {
         out.log(Level.INFO, "Exception while generating Captcha:", (Throwable)var16);
      }
   }
}
