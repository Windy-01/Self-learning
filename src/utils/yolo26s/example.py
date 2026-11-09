from ultralytics import YOLO

# model = YOLO("https://huggingface.co/erayyapagci/yolo26s-question-segmentation-v2/resolve/main/best.pt")
model = YOLO("./weights/yolo26n.pt")
results = model("page.png", imgsz=1280, conf=0.1, save=True)#, save_crop=True)
# page.png仅为示范图片