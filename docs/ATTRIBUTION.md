# Third-party components

| Component | Version | Licence / terms |
|---|---|---|
| AndroidX (core, appcompat, activity, lifecycle, constraintlayout, camera-*) | see `gradle/libs.versions.toml` | Apache-2.0 |
| Material Components for Android | 1.13.0 | Apache-2.0 |
| Kotlin coroutines | 1.10.2 | Apache-2.0 |
| ML Kit Text Recognition v2 (bundled Latin) | 16.0.1 | Proprietary Google SDK, ML Kit Terms of Service: https://developers.google.com/ml-kit/terms |
| JUnit 4 | 4.13.2 | EPL-1.0 (test only) |

Board fixtures in `fixtures/` are wholly original synthetic images with fictional destinations.

The LED digit model `app/src/main/assets/lednet.bin` is our own: trained from scratch with `ml/synth.py` and `ml/train.py` on LED strips we generate ourselves, with no third-party data and no real photos (ADR-021).

## Real station-board photos (test material only)

The real-photo evaluation (`RealPhotoBench`, `RealOcrReplay`) uses these photographs from Wikimedia Commons. The photos themselves are **not** stored in this repository, apart from the edited pictures listed at the end; `bench/push_real.sh` copies local crops to a test device. `app/src/test/resources/real/ocr-frames.txt` holds the text ML Kit recognised on crops of photos 2, 3, 7 and 8, and `truth.csv` holds platform numbers we read off those photos by eye. Both are derived from the photos and are shared under the same licence as the photo they come from.

| # | Photo | Author | Licence |
|---|---|---|---|
| 1 | [CST train Information board](https://commons.wikimedia.org/wiki/File:CST_train_Information_board.jpg) | Superfast1111 | CC BY-SA 3.0 |
| 2 | [Display board for Train Time Table at Howrah Station](https://commons.wikimedia.org/wiki/File:Display_board_for_Train_Time_Table_at_Howrah_Station_P_20171110_180806.jpg) | Sumita Roy Dutta | CC BY-SA 4.0 |
| 3 | [Lucknow NR railway station train status board](https://commons.wikimedia.org/wiki/File:Lucknow_NR_railway_station_train_status_board.jpg) | Ravi Dwivedi | CC BY-SA 4.0 |
| 4 | [Mumbai Central arrival board](https://commons.wikimedia.org/wiki/File:Mumbai_Central_arrival_board.jpg) | Superfast1111 | CC BY-SA 3.0 |
| 5 | [Train Display Board at Visakhapatnam Railway station](https://commons.wikimedia.org/wiki/File:Train_Display_Board_at_Visakhapatnam_Railway_station.jpg) | Adityamadhav83 | CC BY-SA 3.0 |
| 6 | [Train Information Board at Jadabpur](https://commons.wikimedia.org/wiki/File:Train_Information_Board_at_Jadabpur.jpg) | Vikashanand.iisc | CC BY-SA 4.0 |
| 7 | [Train status board at Delhi Junction railway station](https://commons.wikimedia.org/wiki/File:Train_status_board_at_Delhi_Junction_railway_station.jpg) | Ravi Dwivedi | CC BY-SA 4.0 |
| 8 | [Train status board at New Delhi Railway Station, India](https://commons.wikimedia.org/wiki/File:Train_status_board_at_New_Delhi_Railway_Station,_India.jpg) | Ravi Dwivedi | CC BY-SA 4.0 |

Licences: [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The crops are cropped and scaled versions of the originals; no other changes.

## Pictures in the README

`docs/img/row-above.jpg` (photo 8), `docs/img/how.jpg` and `docs/img/demo.gif` (photo 3), and the strip of the board visible in `docs/img/screens.jpg` (photo 3) are adapted from photos by Ravi Dwivedi: cropped, dimmed, with outlines and text added. These four files are shared under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), not under this repository's licence.
