# Native iPhone and iPad screens

Follow the product's own iOS conventions first, then Apple's. A native screen should feel predictable before it feels distinctive. Platform detail is in [navigation-and-flows](../../navigation-and-flows/SKILL.md) and [adaptive-layout-and-spacing](../../adaptive-layout-and-spacing/SKILL.md).

## Structure and controls

- Use a navigation stack for depth, a tab bar for a few top-level places, and sheets for self-contained tasks.
- Keep the edge-swipe back gesture and the safe areas.
- Prefer native controls, menus, alerts, sheets, pickers and text behaviour unless the product has a coherent custom system.
- Keep targets comfortable, text scalable, labels readable by VoiceOver and the reading order sensible.
- Plan for the keyboard, long content, larger text, reduce motion, dark mode and device insets.

## States

Cover what the task needs: loading, empty, error, success, permission denied, offline, disabled and recovery. Feedback is immediate and never relies on colour alone.

If a simulator or build is available, look at one relevant device class and fix clipping, overlap, unsafe-area problems, unreadable text, broken navigation and unreachable controls. Do not demand tools the environment lacks. Then run the finish gate in [SKILL.md](../SKILL.md).
