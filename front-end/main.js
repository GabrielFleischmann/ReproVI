function vincularEventos() {

    const btnVideo = document.getElementById("btnVideo");
    const btnAudio = document.getElementById("btnAudio");

    const estatisticasVideo = document.getElementById("estatisticasVideo");
    const estatisticasAudio = document.getElementById("estatisticas-audio");

    btnVideo.addEventListener("click", () => {
        estatisticasVideo.classList.remove("hide");
        estatisticasAudio.classList.add("hide");

        btnVideo.classList.add("ativa");
        btnAudio.classList.remove("ativa");
    });

    btnAudio.addEventListener("click", () => {
        estatisticasAudio.classList.remove("hide");
        estatisticasVideo.classList.add("hide");

        btnAudio.classList.add("ativa");
        btnVideo.classList.remove("ativa");
    });
}

// var chart = new JSC.Chart("chartDiv", {

//     type: "line",

//     title: {
//         label: {
//             text: "Métricas"
//         }
//     },

//     legend_visible: true,

//     xAxis: {
//         label: {
//             text: "Duração"
//         }
//     },

//     yAxis: [
//         {
//             id: "buffer",
//             label: {
//                 text: "Segundos"
//             },
//             scale: {
//                 range: [0, 16]
//             }
//         },
//         {
//             id: "bitrate",
//             label: {
//                 text: "kbps"
//             },
//             scale: {
//                 range: [0, 5000]
//             }
//         }
//     ],

  
//     series: [
//         {
//             name: "video buffer",
//             color: "#1677FF",
//             yAxis: "buffer",

//             points: [
//                 { x: "00:02", y: 2.4 },
//                 { x: "00:04", y: 0 },
//                 { x: "00:06", y: 0 },
//                 { x: "00:08", y: 6.5 },
//                 { x: "00:10", y: 14.5 }
//             ]
//         },

//         {
//             name: "video bitrate",
//             color: "#FF3344",
//             yAxis: "bitrate",

//             points: [
//                 { x: "00:02", y: 800 },
//                 { x: "00:04", y: 800 },
//                 { x: "00:06", y: 800 },
//                 { x: "00:08", y: 5000 },
//                 { x: "00:10", y: 5000 }
//             ]
//         }

//     ]
// });

document.addEventListener("DOMContentLoaded", () => {
    vincularEventos();
});