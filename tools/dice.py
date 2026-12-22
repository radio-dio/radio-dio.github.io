# 여는 말의 소재를 우연에 맡긴다(작가: "우연히 듣게 되고 싶어. 정하지 않고"). 대본을 쓰기 전에 한 번 굴린다: python3 tools/dice.py
import random
r = random.SystemRandom()
PLACES = ['서울', '인천', '강릉', '부산', '여수', '대전', '제주', '속초', '군산', '목포', '통영', '경주', '포항', '전주', '춘천', '안동', '태백', '울릉도', '백령도', '남해', '담양', '공주', '삼척', '완도']
ISSUE = '오늘 이야깃거리가 있는 고장(검색으로 찾기)'
KINDS = ['날씨'] * 4 + ['절기·기념일(마땅한 것이 없으면 날씨)'] * 3 + ['운세: 76년 용띠'] + ['운세: 염소자리'] + ['소재 없이 바로 이야기로']
places = r.sample(PLACES, 2)
if r.random() < .3: places[r.randrange(2)] = ISSUE
night, drive = r.choice(KINDS), r.choice(KINDS)
while night.startswith('운세') and drive.startswith('운세'): drive = r.choice(KINDS)
for ch, k, p in (('Night', night, places[0]), ('Drive', drive, places[1])):
    print(f'{ch}: {k}' + (f' / 날씨를 쓰게 되면 {p}' if '날씨' in k else ''))
