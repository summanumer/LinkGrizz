"use client";
import type { ReactNode } from "react";
import { useTranslations } from "next-intl";
import { ArrowUpRight, Check, MessageSquare, Workflow } from "lucide-react";
import { BrandLogo } from "@/components/brand-logo";
import styles from "./auth-shell.module.css";
export function AuthShell({ children }: { children: ReactNode }) {
 const t = useTranslations("AuthBrand");
 return <main className={styles.shell}>
  <aside className={styles.story}>
   <div className={styles.eyebrow}><span /> LINKGRIZZ</div>
   <div className={styles.storyContent}>
    <p className={styles.kicker}>{t("eyebrow")}</p>
    <h2>{t("headline")} <span>{t("headlineAccent")}</span></h2>
    <p className={styles.description}>{t("description")}</p>
    <div className={styles.preview} aria-hidden="true">
     <div className={styles.previewHeader}><Workflow size={20} /><span>{t("workflow")}</span><ArrowUpRight size={18} /></div>
     <div className={styles.message}><span className={styles.messageIcon}><MessageSquare size={20} /></span><div><strong>{t("incoming")}</strong><p>{t("conversation")}</p></div><span className={styles.dot} /></div>
     <div className={styles.connector} />
     <div className={styles.reply}><span className={styles.check}><Check size={17} /></span><span>{t("reply")}</span></div>
    </div>
    <p className={styles.tagline}>{t("tagline")}</p>
   </div>
   <div className={styles.storyFooter}>LinkGrizz <span> / </span> Xponent99</div>
  </aside>
  <section className={styles.formPanel}>
   <div className={styles.formContent}><div className={styles.logo}><BrandLogo /></div>{children}</div>
   <footer className={styles.footer}>{t("footer")}</footer>
  </section>
 </main>;
}
