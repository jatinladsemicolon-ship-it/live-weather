---
name: anti-ui-slop
description: >
  Use when a screen looks generic, templated or "AI made", or when asked to
  design, redesign, polish, simplify or pre-ship check an interface so it feels
  specific to its product. Sets a short design contract before designing,
  requires the reachable states, and ends with a finish gate. Do not use for
  choosing navigation (navigation-and-flows), a full accessibility audit
  (accessible-design), a ranked usability findings report
  (ux-review-and-testing) or writing framework code.
---

# Anti UI Slop

Stance: generic UI is what you get when nobody decided what this product is. Frozen: the project's own design system, the product's real content and the user's task. Flexible: the visual direction, once the contract is written.

## Hard rules

- Read the brief, existing screens, components and tokens before designing, and let them outrank this skill. Mechanism: a fresh style laid over an existing system creates a second visual language.
- Write the design contract (see [design-contract.md](references/design-contract.md)) before any layout. Mechanism: without a stated user, task and main action, every choice defaults to the average of all apps, which is what slop is.
- Keep familiar controls familiar. Distinction comes from content, structure, type and imagery, not from strange standard controls. Mechanism: users reuse what they already know about a back button or a switch.
- Design the states the task can reach, not only the happy path. Mechanism: a screen that is only designed full and healthy fails on its first empty list or failed request.
- Use real or clearly marked placeholder content that exercises the layout. Mechanism: "Lorem ipsum" and "User 1" hide wrapping, length and tone problems.
- Never copy another product's branding, copy, imagery or exact layout. Take the structural lesson only. Mechanism: copied surface features carry another brand's identity and legal risk.
- Mobile first, and quote every number with its source. The numbers live in [targets-and-contrast.md](../accessible-design/references/targets-and-contrast.md) and [size-classes.md](../adaptive-layout-and-spacing/references/size-classes.md).
- Describe design decisions, not framework code. Mechanism: the stack's own skills know the project's components.
- Act only on what the user asked. Open the relevant files and check what is already done first; report only what you checked. Reason: guesses and repeated work waste the user's credit.

## Gate

| Situation | Action |
|---|---|
| No product, user or task is known | Ask in one short question, then proceed |
| A design system exists | Extend it; write the contract inside its tokens |
| New screen or major redesign | [new-work.md](references/new-work.md) |
| Dashboard, admin or data-heavy screen | [operate.md](references/operate.md) |
| Existing screen to refine | [polish.md](references/polish.md) |
| Screen is cluttered or overloaded | [distill.md](references/distill.md) |
| Asked to check a built screen | [audit.md](references/audit.md) |
| Native iPhone or iPad screen | [ios.md](references/ios.md) |
| Asked for a ranked findings report | Hand over to [ux-review-and-testing](../ux-review-and-testing/SKILL.md) |

Load at most one playbook per request. Reason: a second playbook pulls the work in two directions and lengthens the reply for no gain.

## Steps

1. **Detect context.** Read what exists: design system, components, tokens, platform, supported sizes, current screens. Note what is unknown.
2. **Write the contract.** Fill the six lines in [design-contract.md](references/design-contract.md). Show it to the user in the reply.
3. **Load one playbook** from the Gate table.
4. **Design the smallest useful slice**, phone first, then say what changes at larger sizes.
5. **Run the finish gate** below, and state what was not checked.

## Finish gate

Pass every line or say which failed and why:

```text
- [ ] The main action is obvious in under five seconds
- [ ] Every reachable state is specified (default, pressed, focused, disabled, loading, empty, error, success)
- [ ] Real or marked placeholder content, including a long value and an empty one
- [ ] One type scale, one spacing scale, one radius and icon style
- [ ] Nothing decorative competes with the task
- [ ] Targets, contrast and text scaling checked with accessible-design
- [ ] Phone, then tablet and desktop behaviour stated
- [ ] Not tested on a real device or with users: said plainly
```

When the environment can render the screen, render and inspect once at phone and large size. Fix clipping, overlap, distorted media, unreachable controls and inert interactions. Do not add more rounds.

## Examples

**Example 1: generic landing screen**
User says: "This onboarding screen looks like every other app. Fix it."
Actions: read the current screen and tokens; write the contract (who, task, main action, what is distinctive about this product); load the polish playbook; keep the system's components and change hierarchy, content and imagery; run the finish gate.
Result: a revised spec that reads as this product, with states and a stated list of what was not tested.

**Example 2: request for a style menu**
User says: "Give me five different visual styles to choose from."
Actions: explain that a menu of styles ignores the product; propose one direction from the contract and one alternative with the trade-off.
Result: a reasoned recommendation instead of a mood board.

## Common issues

- **Screen is clean but still generic.** Cause: no product-specific content or object made prominent. Fix: ask what the user does most and make that the visual centre.
- **Every card has a border, shadow and gradient.** Cause: decoration used for grouping. Fix: group with spacing and alignment first; see [adaptive-layout-and-spacing](../adaptive-layout-and-spacing/SKILL.md).
- **Only the happy path is drawn.** Cause: states skipped. Fix: list states from the task, then design each; see [interaction-feedback-and-forms](../interaction-feedback-and-forms/SKILL.md).

## References

- [design-contract.md](references/design-contract.md): the six-line contract.
- [new-work.md](references/new-work.md), [operate.md](references/operate.md), [polish.md](references/polish.md), [distill.md](references/distill.md), [audit.md](references/audit.md), [ios.md](references/ios.md): the six playbooks, one per request.

## Next

[visual-design-system](../visual-design-system/SKILL.md) for type, colour and tokens; [accessible-design](../accessible-design/SKILL.md) before calling it done.
