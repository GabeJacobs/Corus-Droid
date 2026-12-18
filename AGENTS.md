## Android typography

Use `CorusFont` for Compose text. Keep its Nunito family when adjusting size or weight. Review bare `Text` calls for inherited fonts. Include subtitles and helper text.

Run `python3 scripts/check_text_fonts.py` before committing or shipping UI changes. Pass a base commit to check committed changes. The check covers explicit overrides. Explain intentional exceptions with an inline `system-font: reason` comment.
