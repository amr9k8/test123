package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.CommonUtil;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.io.File;
import java.io.IOException;
import java.lang.ref.SoftReference;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.util.HashMap;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

public final class ContextSensitiveHelpButton extends JButton implements ActionListener, MouseMotionListener, MouseListener, ChangeListener {
   private static Logger out = Logger.getLogger(ContextSensitiveHelpButton.class.getName());
   private ImageIcon helpIcon = null;
   private ImageIcon noHelpIcon = null;
   private JLabel displayLbl;
   private JComponent glassPnl;
   private SoftReference mapRef;
   private Map mapping;
   private URL contextHelpXml;
   private URL prefixURL;
   ContextSensitiveHelpWindow csWin;
   public static URL rootURL = getRootURL();
   private Dimension windowSize = new Dimension(450, 150);
   private ResourceBundle myBundle = null;

   @Override
   public void stateChanged(ChangeEvent e) {
      this.cleanUp();
   }

   public ContextSensitiveHelpButton() {
      this(null);
   }

   public ContextSensitiveHelpButton(ResourceBundle bundle) {
      this("./images/help_contextual.png", "./images/nohelp_contextual.png", bundle);
   }

   public ContextSensitiveHelpButton(String helpIconPath, String noHelpAvailableIconPath) {
      this(helpIconPath, noHelpAvailableIconPath, null);
   }

   public ContextSensitiveHelpButton(String helpIconPath, String noHelpAvailableIconPath, ResourceBundle bundle) {
      this.myBundle = bundle;
      this.helpIcon = Utility.findImage(helpIconPath, null);
      this.noHelpIcon = Utility.findImage(noHelpAvailableIconPath, null);
      this.setIcon(this.helpIcon);
      this.addActionListener(this);
      this.setText(this.getString("Help"));
      this.setName("Help");
   }

   @Override
   public boolean isFocusTraversable() {
      return false;
   }

   public void setHelpAvailableIcon(String helpIcon) {
      this.helpIcon = Utility.findImage(helpIcon, null);
   }

   public void setNoHelpAvailableIcon(String noHelpIcon) {
      this.noHelpIcon = Utility.findImage(noHelpIcon, null);
   }

   public void setHelpWindowSize(Dimension d) {
      if (d != null) {
         this.windowSize = d;
      }
   }

   public Dimension getHelpWindowSize() {
      return this.windowSize;
   }

   public void setPrefixURL(URL prefixURLArg) {
      this.prefixURL = prefixURLArg;
   }

   public void setXmlURL(URL contextHelpXmlArg) {
      this.contextHelpXml = contextHelpXmlArg;
   }

   @Override
   public void actionPerformed(ActionEvent aEvtArg) {
      if (aEvtArg.getSource() == this) {
         try {
            this.mapping = this.parse(this.contextHelpXml);
            this.showGlassPanel();
         } catch (Throwable var3) {
            this.displayError(CommonUtil.getString(MessageConstants.CANNOT_DISPLAY_CONTEXT_HELP), var3);
         }
      } else if (aEvtArg.getActionCommand().equals("DISAPPEARED")) {
         this.csWin.dispose();
         this.csWin = null;
         this.glassPnl.setVisible(false);
         this.cleanUp();
      }
   }

   public void showGlassPanel() {
      if (this.glassPnl == null) {
         Window win = SwingUtilities.windowForComponent(this);
         if (win == null) {
            throw new RuntimeException("Cannot show context sensitive help. Not added to any window");
         }

         if (win instanceof JFrame) {
            this.glassPnl = (JComponent)((JFrame)win).getGlassPane();
         } else {
            if (!(win instanceof JDialog)) {
               throw new RuntimeException("Parent window is not a JFrame or JDialog");
            }

            this.glassPnl = (JComponent)((JDialog)win).getGlassPane();
         }

         this.glassPnl.addMouseListener(this);
         this.glassPnl.addMouseMotionListener(this);
         this.displayLbl = new JLabel();
         this.displayLbl.setIcon(this.helpIcon);
         this.displayLbl.setVisible(false);
         this.glassPnl.add(this.displayLbl);
         Dimension dimSize = this.displayLbl.getPreferredSize();
         int width = this.helpIcon.getIconWidth();
         int height = this.helpIcon.getIconHeight();
         dimSize.width += width;
         if (dimSize.height < height) {
            dimSize.height = height;
         }

         this.displayLbl.setSize(dimSize);
         this.glassPnl.setCursor(Cursor.getPredefinedCursor(0));
         this.glassPnl.setVisible(true);
      }
   }

   @Override
   public void mouseMoved(MouseEvent mEvtArg) {
      this.displayLbl.setLocation(mEvtArg.getX() + 10, mEvtArg.getY());
      this.displayLbl.setVisible(true);
      JComponent contentPane = (JComponent)((JRootPane)this.glassPnl.getParent()).getContentPane();
      mEvtArg = SwingUtilities.convertMouseEvent(this.glassPnl, mEvtArg, contentPane);
      Component comp = SwingUtilities.getDeepestComponentAt(contentPane, mEvtArg.getX(), mEvtArg.getY());
      if (comp != null) {
         String name = comp.getName();

         for (Component parComp = comp.getParent(); name == null && parComp != null; parComp = parComp.getParent()) {
            name = parComp.getName();
         }

         if (name != null) {
            String message = (String)this.mapping.get(name.toLowerCase());
            String url = (String)this.mapping.get(name.toLowerCase() + "_URL");
            if (message != null) {
               this.displayLbl.setIcon(this.helpIcon);
            } else {
               this.displayLbl.setIcon(this.noHelpIcon);
            }
         } else {
            this.displayLbl.setIcon(this.noHelpIcon);
         }
      } else {
         this.displayLbl.setIcon(this.noHelpIcon);
      }
   }

   @Override
   public void mouseClicked(MouseEvent mEvtArg) {
      if (this.csWin == null) {
         if (this.glassPnl != null && this.displayLbl != null) {
            this.glassPnl.remove(this.displayLbl);
            this.glassPnl.setCursor(Cursor.getPredefinedCursor(0));
            JComponent contentPane = (JComponent)((JRootPane)this.glassPnl.getParent()).getContentPane();
            mEvtArg = SwingUtilities.convertMouseEvent(this.glassPnl, mEvtArg, contentPane);
            Component comp = SwingUtilities.getDeepestComponentAt(contentPane, mEvtArg.getX(), mEvtArg.getY());
            if (comp != null) {
               String name = comp.getName();

               for (Component parComp = comp.getParent(); name == null && parComp != null; parComp = parComp.getParent()) {
                  name = parComp.getName();
               }

               if (name != null) {
                  String message = (String)this.mapping.get(name.toLowerCase());
                  String url = (String)this.mapping.get(name.toLowerCase() + "_URL");
                  if (message != null) {
                     Window win = SwingUtilities.windowForComponent(this);
                     if (win instanceof JFrame) {
                        if (this.myBundle != null) {
                           this.csWin = new ContextSensitiveHelpWindow((JFrame)win, this.myBundle);
                        } else {
                           this.csWin = new ContextSensitiveHelpWindow((JFrame)win);
                        }
                     } else if (this.myBundle != null) {
                        this.csWin = new ContextSensitiveHelpWindow((JDialog)win, this.myBundle);
                     } else {
                        this.csWin = new ContextSensitiveHelpWindow((JDialog)win);
                     }

                     this.csWin.setSize(this.windowSize);
                     this.csWin.setActionListener(this);

                     try {
                        URL mainHelp = null;
                        if (url != null && this.prefixURL != null) {
                           if (url.startsWith("/")) {
                              String urlAbsPath = url.substring(url.indexOf(46));

                              try {
                                 url = "file:////" + new File(urlAbsPath).getCanonicalPath();
                              } catch (IOException var12) {
                                 url = "file:////" + new File(urlAbsPath).getAbsolutePath();
                              }
                           }

                           mainHelp = new URL(this.prefixURL, url);
                           if (!this.validateURL(mainHelp)) {
                              mainHelp = null;
                           }
                        } else if (url != null) {
                           mainHelp = new URL(url);
                           if (!this.validateURL(mainHelp)) {
                              mainHelp = null;
                           }
                        } else if (this.prefixURL != null) {
                           mainHelp = this.prefixURL;
                           if (!this.validateURL(mainHelp)) {
                              mainHelp = null;
                           }
                        }

                        this.csWin.showHelpMessage(message, mainHelp);
                     } catch (MalformedURLException var13) {
                        this.displayError(CommonUtil.getString(MessageConstants.CANNOT_DISPLAY_CONTEXT_HELP), var13);
                     }
                  }
               }
            }
         }
      } else {
         this.csWin.disappear(true);
         this.csWin = null;
      }

      if (this.csWin == null && this.glassPnl != null) {
         this.glassPnl.setVisible(false);
         this.cleanUp();
      }
   }

   private void cleanUp() {
      this.glassPnl.setCursor(Cursor.getPredefinedCursor(0));
      this.glassPnl.removeMouseListener(this);
      this.glassPnl.removeMouseMotionListener(this);
      this.glassPnl.remove(this.displayLbl);
      this.mapping = null;
      this.glassPnl = null;
      this.displayLbl = null;
   }

   public Map parse(URL urlArg) throws Exception {
      if (urlArg == null) {
         throw new RuntimeException("Xml file url not set");
      } else {
         if (this.mapRef == null || this.mapRef.get() == null) {
            DocumentBuilderFactory docBuilderFactory = DocumentBuilderFactory.newInstance();
            docBuilderFactory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            docBuilderFactory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            docBuilderFactory.setIgnoringElementContentWhitespace(true);
            docBuilderFactory.setIgnoringComments(true);
            DocumentBuilder docBuilder = docBuilderFactory.newDocumentBuilder();
            InputSource source = new InputSource(urlArg.openStream());
            source.setSystemId(urlArg.toString());
            Document doc = docBuilder.parse(source);
            NodeList nl = doc.getDocumentElement().getChildNodes();
            HashMap map = new HashMap();
            int i = 0;

            for (int j = nl.getLength(); i < j; i++) {
               if (nl.item(i) instanceof Element) {
                  Element el = (Element)nl.item(i);
                  NodeList childList = el.getChildNodes();
                  int k = 0;

                  for (int m = childList.getLength(); k < m; k++) {
                     if (childList.item(k) instanceof CDATASection) {
                        CDATASection cds = (CDATASection)childList.item(k);
                        map.put(el.getAttribute("id").toLowerCase(), cds.getData());
                        String attr = el.getAttribute("url");
                        if (attr != null && attr.length() != 0) {
                           map.put(el.getAttribute("id").toLowerCase() + "_URL", attr);
                        }
                        break;
                     }
                  }
               }
            }

            this.mapRef = new SoftReference<>(map);
         }

         return (Map)this.mapRef.get();
      }
   }

   public static ContextSensitiveHelpButton getHelpButton(String xmlFileArg, String helpFileArg) {
      return getHelpButton(xmlFileArg, helpFileArg, null);
   }

   public static ContextSensitiveHelpButton getHelpButton(String xmlFileArg, String helpFileArg, ResourceBundle bundle) {
      return getHelpButton(xmlFileArg, helpFileArg, "./images/help_contextual.png", "./images/nohelp_contextual.png", bundle);
   }

   public static ContextSensitiveHelpButton getHelpButton(String xmlFileArg, String helpFileArg, String helpIconPath, String noHelpAvailableIconPath) {
      return getHelpButton(xmlFileArg, helpFileArg, helpIconPath, noHelpAvailableIconPath, null);
   }

   public static ContextSensitiveHelpButton getHelpButton(
      String xmlFileArg, String helpFileArg, String helpIconPath, String noHelpAvailableIconPath, ResourceBundle bundle
   ) {
      ContextSensitiveHelpButton cshButton = new ContextSensitiveHelpButton(helpIconPath, noHelpAvailableIconPath, bundle);

      try {
         if (helpFileArg != null) {
            try {
               helpFileArg = new File(helpFileArg).getCanonicalPath();
            } catch (IOException var7) {
               helpFileArg = new File(helpFileArg).getAbsolutePath();
            }

            cshButton.setPrefixURL(new URL("file", "", "//" + helpFileArg.replace('\\', '/')));
         }

         cshButton.setXmlURL(new URL(rootURL, xmlFileArg));
      } catch (MalformedURLException var8) {
         out.log(
            Level.SEVERE,
            "\"Unable to get proper urls for helpXMLFile which is :: " + xmlFileArg + " or " + " helpHtmlFile which is :: " + helpFileArg,
            (Throwable)var8
         );
         ConsoleOut.println("Unable to get proper urls for helpXMLFile which is :: " + xmlFileArg + " or " + " helpHtmlFile which is :: " + helpFileArg);
         cshButton.setEnabled(false);
      }

      return cshButton;
   }

   private boolean validateURL(URL url) {
      URLConnection connect = null;
      if (url != null) {
         try {
            connect = url.openConnection();
         } catch (IOException var6) {
            this.displayError(CommonUtil.getString(MessageConstants.VALIDATING_HELP_FILE_URL), var6);
         }

         if (!(connect instanceof HttpURLConnection)) {
            String fileStr = url.getFile();
            File file = new File(fileStr);
            if (file.exists()) {
               return true;
            }

            return false;
         }

         int state = 0;

         try {
            state = ((HttpURLConnection)connect).getResponseCode();
            if (state == 200) {
               return true;
            }
         } catch (IOException var5) {
            this.displayError(CommonUtil.getString(MessageConstants.VALIDATING_HELP_FILE_URL), var5);
         }
      }

      return false;
   }

   private static URL getRootURL() {
      try {
         String userDir = System.getProperty("user.dir");
         return new File(userDir).toURL();
      } catch (Exception var1) {
         var1.printStackTrace();
         return null;
      }
   }

   @Override
   public void mouseReleased(MouseEvent mEvtArg) {
   }

   @Override
   public void mouseDragged(MouseEvent mEvtArg) {
   }

   @Override
   public void mouseEntered(MouseEvent mEvtArg) {
   }

   @Override
   public void mouseExited(MouseEvent mEvtArg) {
   }

   @Override
   public void mousePressed(MouseEvent mEvtArg) {
   }

   private String getString(String key) {
      String ret = null;
      if (this.myBundle != null) {
         try {
            ret = this.myBundle.getString(key);
         } catch (Exception var4) {
         }
      }

      return ret != null && !ret.equals("") ? ret : key.trim();
   }

   private void displayError(String message, Throwable ex) {
      out.log(Level.SEVERE, message, ex);
      UMOptionPane.showErroDialog(this.getParent(), message);
   }
}
