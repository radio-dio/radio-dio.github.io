# 여는 말의 소재를 우연에 맡긴다(작가: "우연히 듣게 되고 싶어. 정하지 않고"). 대본을 쓰기 전에 한 번 굴린다: python3 tools/dice.py
import random
r = random.SystemRandom()
PLACES = ['서울', '인천', '강릉', '부산', '여수', '대전', '제주', '속초', '군산', '목포', '통영', '경주', '포항', '전주', '춘천', '안동', '태백', '울릉도', '백령도', '남해', '담양', '공주', '삼척', '완도']
ISSUE = '오늘 이야깃거리가 있는 고장(검색으로 찾기)'
KINDS = ['날씨'] * 4 + ['절기·기념일(마땅한 것이 없으면 날씨)'] * 3 + ['운세'] * 2 + ['소재 없이 바로 이야기로']
SIGNS = ['쥐띠', '소띠', '호랑이띠', '토끼띠', '용띠', '뱀띠', '말띠', '양띠', '원숭이띠', '닭띠', '개띠', '돼지띠',
         '양자리', '황소자리', '쌍둥이자리', '게자리', '사자자리', '처녀자리', '천칭자리', '전갈자리', '사수자리', '염소자리', '물병자리', '물고기자리']
places = r.sample(PLACES, 2)
if r.random() < .3: places[r.randrange(2)] = ISSUE
night, drive = r.choice(KINDS), r.choice(KINDS)
while night.startswith('운세') and drive.startswith('운세'): drive = r.choice(KINDS)
for ch, k, p in (('Night', night, places[0]), ('Drive', drive, places[1])):
    print(f'{ch}: {k}' + (f': {r.choice(SIGNS)}' if k == '운세' else '') + (f' / 날씨를 쓰게 되면 {p}' if '날씨' in k else ''))
