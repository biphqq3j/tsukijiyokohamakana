"""Regenerate assets/joyo.txt from the agency's 2010 Cabinet notification PDF.
Usage: python3 tools/joyo.py build/joyo.pdf > build/joyo.txt
Requires pdfplumber only for regeneration, never for building the app.
"""
import collections
import hashlib
import re
import sys
import unicodedata
from pathlib import Path

import pdfplumber

SHA = 'd9f28aeb4ce8250dbde07de20ac66cca71805ba09d94e4942c752dffa84d8d42'


# Reviewed compound readings, including rendaku and geminate consonants.
OVERRIDES = dict(pair.split('=') for pair in """
行脚=あんぎゃ 一般=いっぱん 黄金=おうごん 括弧=かっこ 滑走=かっそう 葛藤=かっとう
寄贈=きぞう 近所=きんじょ 屈伸=くっしん 結婚=けっこん 滑稽=こっけい 裁判=さいばん
疾患=しっかん 漆黒=しっこく 嫉妬=しっと 失敗=しっぱい 将棋=しょうぎ 神社=じんじゃ
折衝=せっしょう 接触=せっしょく 折衷=せっちゅう 率先=そっせん 誕生=たんじょう
鉄筋=てっきん 撤兵=てっぺい 店舗=てんぽ 登山=とざん 人間=にんげん 熱湯=ねっとう
白髪=はくはつ 発射=はっしゃ 必死=ひっし 匹敵=ひってき 沸騰=ふっとう 敏速=びんそく
綿布=めんぷ 文字=もじ 問答=もんどう 合併=がっぺい 経済=けいざい 茶菓=ちゃか
東西=とうざい 冬至=とうじ 平等=びょうどう 風情=ふぜい 坊主=ぼうず 雑兵=ぞうひょう
""".split())


def rows(path):
    if hashlib.sha256(Path(path).read_bytes()).hexdigest() != SHA:
        raise ValueError("Unexpected PDF edition. Verify column boundaries before extraction.")
    with pdfplumber.open(path) as doc:
        for page in doc.pages[10:161]:
            lines = collections.defaultdict(lambda: ['', '', ''])
            for cell in page.chars:
                glyph = unicodedata.normalize('NFKC', cell['text']).strip()
                x, y, size = (round(cell[k], 1) for k in ('x0', 'top', 'size'))
                # Heading glyphs have a taller font than their readings on the same line.
                if size == 18 and x < 108:
                    lines[round(y + 6.8)][0] += glyph
                elif size == 10.5 and 169 < x < 244:
                    lines[round(y)][1] += glyph
                elif size == 10.5 and 244 <= x < 396:
                    lines[round(y)][2] += glyph
            for key in sorted(lines):
                yield lines[key]
            page.close()


def hira(text):
    return ''.join(chr(ord(c) - 96) if 'ァ' <= c <= 'ヶ' else c for c in text)


def extract(lines):
    headings = set()
    entries = collections.defaultdict(dict)
    compounds = collections.defaultdict(lambda: collections.defaultdict(set))
    for heading, sound, examples in lines:
        if heading:
            assert len(heading) == 1 and heading not in headings, heading
            headings.add(heading)
            kanji = heading
        if not sound or sound == '音訓':
            continue
        reading = hira(sound)
        assert re.fullmatch('[ぁ-ゖ]+', reading), reading
        forms = examples.split(',')
        # Match kana suffixes in the examples to preserve okurigana (e.g. 食べる).
        suffixes = [word[1:] for word in forms if word.startswith(kanji)
                    and reading.endswith(word[1:]) and len(word[1:]) < len(reading)]
        suffix = max(suffixes, key=len, default='') if reading == sound else ''
        entries[reading][kanji + suffix] = None
        if suffix:
            entries[reading[:-len(suffix)]][kanji] = None
        # Keep two-character compounds only when both headings independently
        # give a unique on-reading for this very example. Do not infer sandhi.
        if reading != sound:
            for word in forms:
                if len(word) == 2 and kanji in word and word[0] != word[1]:
                    compounds[word][kanji].add(reading)
    assert len(headings) == 2136
    for word, parts in compounds.items():
        if len(parts) == 2 and all(len(values) == 1 for values in parts.values()):
            reading = ''.join(next(iter(parts[c])) for c in word)
            entries[OVERRIDES.get(word, reading)][word] = None
    return entries


if __name__ == '__main__':
    data = extract(rows(sys.argv[1]))
    for key in sorted(data):
        print(key, *data[key])
