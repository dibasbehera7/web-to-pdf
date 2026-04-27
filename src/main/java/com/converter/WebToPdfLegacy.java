package com.converter;

import com.microsoft.playwright.*;
import java.nio.file.Paths;

import com.microsoft.playwright.options.WaitUntilState;

import com.microsoft.playwright.options.Margin;

public class WebToPdfLegacy {

    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java -jar web-to-pdf-1.0.jar <URL> <Output_File_Path.pdf>");
            System.exit(1);
        }

        String targetUrl = args[0];
        String outputPdfPath = args[1];

        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            targetUrl = "https://" + targetUrl;
        }

        System.out.println("Initializing Playwright...");

        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch();
            BrowserContext context = browser.newContext();
            Page page = context.newPage();

            System.out.println("Navigating to: " + targetUrl);
            page.navigate(targetUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.NETWORKIDLE));

            // System.out.println("Rendering page to PDF...");
            // page.pdf(new Page.PdfOptions()
            //         .setPath(Paths.get(outputPdfPath))
            //         .setFormat("A4")
            //         .setPrintBackground(true));

            // --- THE NEW FIX: TRIGGER LAZY LOADED IMAGES ---
            System.out.println("Scrolling page to load hidden diagrams...");
            
            // 1. Tell all images to load immediately rather than waiting
            page.evaluate("() => document.querySelectorAll('img').forEach(img => img.setAttribute('loading', 'eager'))");
            
            // 2. Smoothly scroll to the bottom of the page to trigger intersection observers
            page.evaluate("async () => {" +
                    "  await new Promise((resolve) => {" +
                    "    var totalHeight = 0;" +
                    "    var distance = 100;" +
                    "    var timer = setInterval(() => {" +
                    "      var scrollHeight = document.body.scrollHeight;" +
                    "      window.scrollBy(0, distance);" +
                    "      totalHeight += distance;" +
                    "      if(totalHeight >= scrollHeight - window.innerHeight){" +
                    "        clearInterval(timer);" +
                    "        resolve();" +
                    "      }" +
                    "    }, 50);" + // Scrolls 100px every 50 milliseconds
                    "  });" +
                    "}");

            // Give the network 2 extra seconds to finish downloading the final images
            page.waitForTimeout(2000); 

            // --- ALL PREVIOUS CSS FIXES ---
            String cssToInject = 
                "/* 1. HIDE HEADERS, FOOTERS, AND CHATBOTS */ " +
                "header, footer, nav, .header, .footer, .nav, " +
                "[id*='chat'], [class*='chat'], [id*='widget'], [class*='widget'], " +
                "[id*='help'], [class*='help'], [id*='support'], [class*='support'], " +
                "[style*='position: fixed'], [style*='position: absolute'], iframe { display: none !important; } " +
                
                "/* 2. PREVENT DIAGRAMS/IMAGES FROM GETTING CUT OFF OR SPLIT */ " +
                "img, svg, canvas, picture, figure { " +
                "    max-width: 100% !important; " + 
                "    height: auto !important; " +    
                "    page-break-inside: avoid !important; " + 
                "} " +
                
                "/* 3. FORCE LONG URLS AND TEXT TO WRAP */ " +
                "a, p, span, div, li, td, th { " +
                "    overflow-wrap: break-word !important; " +
                "    word-wrap: break-word !important; " +
                "    word-break: break-word !important; " +
                "}";

            page.addStyleTag(new Page.AddStyleTagOptions().setContent(cssToInject));

            System.out.println("Rendering page to PDF...");
            
            Page.PdfOptions pdfOptions = new Page.PdfOptions()
                    .setPath(Paths.get(outputPdfPath))
                    .setFormat("A4")
                    .setPrintBackground(true)
                    .setDisplayHeaderFooter(false) 
                    .setMargin(new Margin().setTop("60px").setBottom("60px").setLeft("40px").setRight("40px"));

            page.pdf(pdfOptions);

            System.out.println("Success! Clean PDF saved to: " + outputPdfPath);

            context.close();
            browser.close();
        } catch (Exception e) {
            System.err.println("An error occurred during conversion:");
            e.printStackTrace();
        }
    }
}
