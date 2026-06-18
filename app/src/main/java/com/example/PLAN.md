# Design & Implementation Plan: Wildschaden App Enhancements

We are implementing major requested features to improve the Wildschaden system, enhancing both user experience (UX) and the business automation layer.

## 1. Modular Damage Calculator Component
- **Regional Market Constants**: Predefined Kammer BW price constants (Maize/Silomais: 0.65 €/m², Grasslands/Wiese: 0.85 €/m², Wheat: 0.45 €/m², Potato: 1.80 €/m², etc.).
- **Dynamic Estimates**: Calculate estimated compensation based on area size ($m^2$), crop type, and loss intensity percentages (or harrowing intensities for grasslands).
- **Standalone Component**: Put in `DamageCalculatorComponent.kt` and integrate cleanly into `KalkulatorScreen.kt`.

## 2. Immersive Damage Detail Modal
- **Comprehensive View**: Open `DamageDetailModal` when clicking an item from the main reports list.
- **Topographical Map Preview**: Render a local high-fidelity topological map preview (centered on Rechberg/Swabian Alps landscape) showing the exact location pin.
- **On-the-fly Calculator Integration**: Let users edit the area, crop type, and severity levels directly in the report detail modal and save updated estimations.
- **Photo Lightbox**: Tap on the uploaded thumbnail to open a sleek, full-screen lightbox overlay.

## 3. Automated Notification & Email Simulation Service
- **System Notification**: Create and register the "Wildschaden-Alarme" notification channel, triggering high-priority system alerts on new submissions.
- **Smart Pächter Routing**: Direct the report to specific hunters depending on the location / crop area (e.g. Forest-Pächter vs Field-Pächter).
- **SMTP Email Simulator**: Simulate detailed SMTP e-mails dispatched automatically to the Jagdvorstand and assigned hunter.
- **Notification Log Viewer**: Add an expandable event log inside `AdminEinstellungenScreen.kt` to view dispatched notifications and explore simulated email content.
